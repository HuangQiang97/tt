package tiktoc.common.component;

import lombok.extern.slf4j.Slf4j;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 时间环计数器
 * Ticker线程：单线程调度器，每秒钟原子性地递增 writeSequence，标志着一个时间窗口的关闭，并将其"发布"给消费者。
 * 多线程协同消费：
 * - 消费者线程池中的每个线程都在自旋等待
 * - 通过对 consumedSequence 进行 CAS 操作来"声明"对某个槽位的处理权
 * - 这种无锁的协同方式，允许多个线程并行处理不同的槽位，提高消费吞吐量
 * 自旋退避策略：当没有可消费数据时（consumedSequence 追上 writeSequence），
 * 消费者线程会使用 LockSupport.parkNanos 进行短暂的休眠。
 */
@Slf4j
public class TimeRingCounter implements Closeable {

    private final int ringSize;
    private final String name;
    // 消费逻辑
    private final Consumer<Map<Long, Integer>> dataConsumer;
    // 环状缓冲区，每个槽位是一个原子引用，指向当前时间窗口的计数Map
    private final List<AtomicReference<ConcurrentHashMap<Long, LongAdder>>> ringBuffer;

    // 每秒更新一次，代表可消费上限
    private final AtomicLong writeSequence = new AtomicLong(-1);
    // 多个消费线程通过CAS竞争更新，代表已消费的进度
    private final AtomicLong consumedSequence = new AtomicLong(-1);
    // 调度Ticker线程和消费者线程池
    private final ScheduledExecutorService tickerScheduler;
    private final ExecutorService consumerExecutor;
    private volatile boolean running = true;

    public TimeRingCounter(String name, int ringSize, int consumerThreads, Consumer<Map<Long, Integer>> dataConsumer) {
        if (ringSize <= 1) {
            throw new IllegalArgumentException("Ring size must be greater than 1.");
        }
        if (consumerThreads <= 0) {
            throw new IllegalArgumentException("Must have at least one consumer thread.");
        }
        this.name = name;
        this.ringSize = ringSize;
        this.dataConsumer = dataConsumer;
        this.ringBuffer = new ArrayList<>(ringSize);
        for (int i = 0; i < ringSize; i++) {
            this.ringBuffer.add(new AtomicReference<>(new ConcurrentHashMap<>()));
        }
        // 启动调度器和消费者线程池
        this.tickerScheduler = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "Ticker-" + name));
        this.consumerExecutor = Executors.newFixedThreadPool(consumerThreads, r -> new Thread(r, "Consumer-" + name));
        start();
    }

    private void start() {
        // 启动Ticker，每秒推进一次写指针
        tickerScheduler.scheduleAtFixedRate(this::tick, 2, 1, TimeUnit.SECONDS);
        for (int i = 0; i < ((ThreadPoolExecutor) consumerExecutor).getCorePoolSize(); i++) {
            consumerExecutor.submit(new ConsumerTask());
        }
        log.info("ConcurrentTimeRingCounter [{}] started with {} consumer threads.", name, ((ThreadPoolExecutor) consumerExecutor).getCorePoolSize());
    }

    public void increment(Long key) {
        increment(key, 1);
    }

    public void increment(Long key, Integer value) {
        // 开启乐观重试循环
        for (; ; ) {
            long currentWriteSeq = writeSequence.get();
            if (currentWriteSeq < 0) {
                // Ticker尚未开始
                LockSupport.parkNanos(1_000);
                continue;
            }

            int index = (int) (currentWriteSeq % ringSize);
            ConcurrentHashMap<Long, LongAdder> currentMap = ringBuffer.get(index).get();

            // 验证时间窗口是否已经切换（在写入前检查）
            if (writeSequence.get() != currentWriteSeq) {
                // 时间窗口已切换，重试
                log.debug("Time window switched during increment for key [{}]. Retrying...", key);
                continue;
            }

            // 原子递增操作
            currentMap.computeIfAbsent(key, k -> new java.util.concurrent.atomic.LongAdder()).add(value);

            // 二次验证时间窗口是否已经切换
            if (writeSequence.get() == currentWriteSeq) {
                // 写入成功
                return;
            }

            // 如果时间窗口在写入后发生了切换，需要回滚当前写入
            // 只回滚当前key的值，不影响其他线程的写入
            LongAdder adder = currentMap.get(key);
            if (adder != null) {
                adder.add(-value); // 回滚当前写入
                if (adder.longValue() <= 0) {
                    currentMap.remove(key); // 如果值为0或负数，删除该key
                }
            }
            log.debug("Race condition detected in increment for key [{}]. Rolled back and retrying...", key);
        }
    }

    // Ticker线程执行的任务：推进写指针
    private void tick() {
        try {
            long nextWriteSeq = writeSequence.incrementAndGet();
            long safeConsumedSeq = consumedSequence.get();

            // 安全检查：如果写指针即将追上读指针（环绕一圈），说明消费严重滞后
            if (nextWriteSeq - safeConsumedSeq >= ringSize) {
                log.error("[FATAL] Ring buffer overflow for counter [{}]! Write sequence is about to lap consumed sequence. " +
                                "Write: {}, Consumed: {}. This indicates consumers cannot keep up. Data may be lost.",
                        name, nextWriteSeq, safeConsumedSeq);
            }

            // 为下一个时间窗口准备一个空的HashMap
            int nextSlotIndex = (int) ((nextWriteSeq + 1) % ringSize);
            ringBuffer.get(nextSlotIndex).set(new ConcurrentHashMap<>());

        } catch (Exception e) {
            log.error("Ticker thread for [{}] encountered an error", name, e);
        }
    }

    @Override
    public void close() {
        if (!running) {
            return;
        }
        running = false;
        log.info("Shutting down ConcurrentTimeRingCounter [{}]...", name);

        // 关闭 Ticker 和消费者线程池
        tickerScheduler.shutdown();
        consumerExecutor.shutdown();
        try {
            if (!tickerScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                tickerScheduler.shutdownNow();
            }
            if (!consumerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                consumerExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            tickerScheduler.shutdownNow();
            consumerExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("ConcurrentTimeRingCounter [{}] shutdown complete.", name);
    }

    /**
     * 消费者任务，每个消费者线程执行一个
     */
    private class ConsumerTask implements Runnable {
        @Override
        public void run() {
            while (running) {
                long currentConsumed = consumedSequence.get();
                long currentWrite = writeSequence.get();

                // 如果消费进度追上了写入进度，说明没有可消费的数据
                if (currentConsumed >= currentWrite) {
                    // 退避策略，避免CPU空转
                    LockSupport.parkNanos(1_000_000);
                    continue;
                }

                // 尝试通过CAS认领下一个待消费的槽位
                // 只有当期望值 (currentConsumed) 与原子变量的当前值相同时，才会更新为新值 (currentConsumed + 1)
                // 如果CAS失败，说明其他线程已经认领了这个槽位，循环会立即重试下一个
                if (consumedSequence.compareAndSet(currentConsumed, currentConsumed + 1)) {
                    // CAS成功，本线程获得处理权
                    int indexToConsume = (int) (currentConsumed % ringSize);
                    Map<Long, LongAdder> dataToProcess = ringBuffer.get(indexToConsume).get();
                    if (dataToProcess != null && !dataToProcess.isEmpty()) {
                        try {
                            // 转换数据格式为不可变的Map
                            Map<Long, Integer> snapshot = dataToProcess.entrySet().stream()
                                    .collect(Collectors.toMap(Map.Entry::getKey, entry -> (int) entry.getValue().longValue()));
                            dataConsumer.accept(snapshot);
                        } catch (Exception e) {
                            log.error("Data consumer for [{}] threw an exception while processing slot {}", name, indexToConsume, e);
                        }
                    }
                }

            }
        }
    }
}