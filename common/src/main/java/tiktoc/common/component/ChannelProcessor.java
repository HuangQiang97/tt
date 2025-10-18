package tiktoc.common.component;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 消息缓冲队列虚拟线程消费者
 *
 * @author huangqiang 2025/4/23 下午10:28
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class ChannelProcessor<T> {
    // 数据源
    private final BlockingQueue<T> queue;
    // 消费行为
    private final Consumer<T> consumerLogic;
    @Getter
    private final String processorName;
    private final AtomicBoolean running = new AtomicBoolean(false);
    // 虚拟线程
    private final AtomicReference<Thread> virtualThread = new AtomicReference<>();
    private final Object startStopLock = new Object();

    public ChannelProcessor(BlockingQueue<T> queue, Consumer<T> consumerLogic, String processorName) {
        if (queue == null) {
            throw new IllegalArgumentException("Queue cannot be null");
        }
        if (consumerLogic == null) {
            throw new IllegalArgumentException("Consumer logic cannot be null");
        }
        this.queue = queue;
        this.consumerLogic = consumerLogic;
        this.processorName = (processorName == null || processorName.isEmpty()) ? "ChanProcessorThread" : processorName;
    }

    public void start() {
        synchronized (startStopLock) {
            if (running.get()) {
                log.warn("[{}] Processor is already running.", processorName);
                return;
            }
            Runnable task = this::consumeLoop;
            Thread newThread = Thread.ofVirtual()
                    .name(processorName + "-" + System.currentTimeMillis())
                    .unstarted(task);
            this.virtualThread.set(newThread);
            newThread.start();
        }
    }

    private void consumeLoop() {
        log.info("[{}] Virtual thread started. Consuming from queue...", processorName);
        running.set(true);
        try {
            while (!Thread.currentThread().isInterrupted() && running.get()) {
                try {
                    T element = queue.poll(100, TimeUnit.MILLISECONDS);
                    if (element != null) {
                        consumerLogic.accept(element);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    running.set(false);
                    log.info("[{}] Interrupt signal received. Stopping consumption.", processorName);
                    // 不使用break/continue，退出由while条件控制
                } catch (Exception e) {
                    log.error("[{}] Unexpected error during queue take or processing loop.", processorName, e);
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        running.set(false);
                        log.warn("[{}] Sleep interrupted after unexpected error.", processorName);
                    }
                }
            }
        } finally {
            running.set(false);
            log.info("[{}] Virtual thread finished.", processorName);
        }
    }

    public void stop() {
        synchronized (startStopLock) {
            if (!running.get()) {
                log.warn("[{}] Processor is not running or already stopped.", processorName);
                return;
            }

            log.info("[{}] Requesting processor stop by interrupting virtual thread...", processorName);
            running.set(false);

            // 发送中断信号
            Thread thread = virtualThread.get();
            if (thread != null) {
                thread.interrupt();

                // 等待线程结束，最多等待5秒
                try {
                    thread.join(5000);
                } catch (InterruptedException e) {
                    log.warn("[{}] Interrupted while waiting for virtual thread to stop", processorName);
                    Thread.currentThread().interrupt();
                }

                virtualThread.set(null);
            }
        }
    }

    public boolean isRunning() {
        return running.get();
    }
}
