package tiktoc.push.component;

import lombok.extern.slf4j.Slf4j;
import tiktoc.common.component.ChannelProcessor;
import tiktoc.common.util.BrotilUtil;
import tiktoc.push.config.RoomConfig;
import tiktoc.push.service.PushService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * video_room,live_room基类，定义消息批量缓冲处理逻辑
 * R：单条消息，P：单挑消息转换后的载荷，B：批量消息载荷
 *
 * @author huangqiang 2025/4/24 下午9:54
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public abstract class Room<R, P, B> implements AutoCloseable {
    private final RoomConfig roomConfig;
    // 用于将BatchMsg推送到comet
    private final PushService pushService;
    private final String roomId;
    // 存储到来的消息，等待批量处理
    private final ArrayBlockingQueue<R> messageChan;

    // 取消room批处理超时计时器，用于在sigTime内达到roomBatch数量时，取消定时发送任务
    private final AtomicReference<ScheduledFuture<?>> cancelMsgSigTimer = new AtomicReference<>(null);
    // 取消room空闲超时计时器，用于有消息到来时，取消room超时关闭任务
    private final AtomicReference<ScheduledFuture<?>> cancelRoomIdleTimer = new AtomicReference<>(null);
    // 共享的调度器执行器，用于定时任务
    private static final ScheduledExecutorService SHARED_SCHEDULER =
            Executors.newScheduledThreadPool(Runtime.getRuntime().availableProcessors(),
                    r -> Thread.ofVirtual().name("room-scheduler-" + System.currentTimeMillis()).unstarted(r));

    // req to payload
    Function<R, P> payloadConstructor;
    // roomId,payload to batch payload
    BiFunction<String, List<P>, B> batchPayloadConstructor;
    // sigTime内收到消息数
    private volatile int msgCount = 0;
    // 批量缓存消息
    private volatile List<P> msgBuffer;
    // 消息处理器：处理chan中的消息，将消息写入buffer中，然后批量推送到pushJob中
    private ChannelProcessor<R> messageProcessor;

    private volatile boolean processingStarted = false;
    private final Object processingLock = new Object();

    static {
        // 添加JVM关闭钩子来清理共享资源
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            SHARED_SCHEDULER.shutdown();
            try {
                if (!SHARED_SCHEDULER.awaitTermination(5, TimeUnit.SECONDS)) {
                    SHARED_SCHEDULER.shutdownNow();
                }
            } catch (InterruptedException e) {
                SHARED_SCHEDULER.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }));
    }

    protected Room(String roomId, RoomConfig roomConfig, PushService pushService,
                   Function<R, P> payloadConstructor,
                   BiFunction<String, List<P>, B> batchPayloadConstructor) {
        this.roomId = roomId;
        this.roomConfig = roomConfig;
        this.pushService = pushService;
        this.payloadConstructor = payloadConstructor;
        this.batchPayloadConstructor = batchPayloadConstructor;
        this.messageChan = new ArrayBlockingQueue<>(roomConfig.roomBatch * 2);
        this.startProcessing();
    }

    public boolean pushMessage(R req) {
        if (!processingStarted || req == null) {
            return false;
        }
        return messageChan.offer(req);
    }

    /**
     * 启动房间的消息处理
     */
    public void startProcessing() {
        synchronized (processingLock) {
            if (processingStarted) {
                log.warn("Room [{}]: Processing already started.", roomId);
                return;
            }

            log.info("Room [{}]: Starting processing... BatchSize={}, SigTime={}, IdleTime={}",
                    roomId, roomConfig.roomBatch, roomConfig.roomSignal, roomConfig.roomIdle);
            this.msgBuffer = new ArrayList<>(roomConfig.roomBatch);
            // 当前批次已处理信息
            this.msgCount = 0;
            // 消息消费者
            Consumer<R> messageConsumer = this::processMessage;
            this.messageProcessor = new ChannelProcessor<>(this.messageChan, messageConsumer,
                    "Room Message Processor for room:" + roomId);
            this.messageProcessor.start();
            resetRoomIdleTimer();
            processingStarted = true;
        }
    }

    /**
     * 停止房间的消息处理，并释放资源。
     */
    public void stopProcessing() {
        synchronized (processingLock) {
            if (!processingStarted) {
                log.warn("Room [{}]: Processing not started or already stopped.", roomId);
                return;
            }
            log.info("Room [{}]: Stopping processing...", roomId);
            processingStarted = false;

            // 先刷新剩余消息
            flushBuffer();

            if (this.messageProcessor != null) {
                this.messageProcessor.stop();
                this.messageProcessor = null;
            }

            // 停止消息批处理超时返送、停止room空闲超时处理
            cancelTimer(cancelMsgSigTimer);
            cancelTimer(cancelRoomIdleTimer);

            // 清理资源
            if (this.msgBuffer != null) {
                this.msgBuffer.clear();
                this.msgBuffer = null;
            }
            this.msgCount = 0;

            // 删除房间
            try {
                deleteRoom(pushService, roomId);
            } catch (Exception e) {
                log.error("Room [{}]: Error deleting room", roomId, e);
            }

            log.info("Room [{}]: Processing stopped.", roomId);
        }
    }

    @Override
    public void close() {
        stopProcessing();
    }

    /**
     * 从pushJob中删除房间
     */
    abstract void deleteRoom(PushService pushService, String roomId);

    /**
     * 处理单个到来的消息
     */
    private void processMessage(R req) {
        if (!processingStarted || req == null) {
            return;
        }

        synchronized (this) {
            if (!processingStarted || msgBuffer == null) {
                return;
            }

            try {
                // req->payload
                P payload = payloadConstructor.apply(req);
                if (payload != null) {
                    msgBuffer.add(payload);
                    msgCount++;

                    if (msgCount == 1) {
                        // 当前房间有消息到来，取消room空闲计时器
                        cancelTimer(cancelRoomIdleTimer);
                        // 重置消息批次超时计时器
                        resetMsgSigTimer();
                    } else if (msgCount >= roomConfig.roomBatch) {
                        // 批次达到大小阈值，立即发送
                        // 取消批次计时器，准备开始下一个周期
                        cancelTimer(cancelMsgSigTimer);
                        // 发送缓冲区内容并重置空闲计时器
                        flushBuffer();
                    }
                }
                // 如果批次未满且消息数量未达标，等待下一个消息或 msgSigTimer计时器触发
            } catch (Exception e) {
                log.error("Room [{}]: Error processing message or writing to buffer. Batch count: {}", roomId, msgCount, e);
            }
        }
    }

    /**
     * 发送缓冲区中的数据，重置状态，并设置空闲计时器
     */
    private synchronized void flushBuffer() {
        if (!processingStarted || msgBuffer == null || msgBuffer.isEmpty()) {
            if (processingStarted) {
                resetRoomIdleTimer();
            }
            return;
        }

        try {
            // 缓存消息队列转为批量消息对象
            B batchBroadcastRoomReq = batchPayloadConstructor.apply(roomId, new ArrayList<>(msgBuffer));
            // 序列化并压缩
            byte[] data = BrotilUtil.compress(batchBroadcastRoomReq);

            // PushJob 批量发送数据
            broadcastRoom(pushService, data);

            log.debug("Room [{}]: Flushed {} messages", roomId, msgCount);
        } catch (Exception e) {
            log.error("Room [{}]: Error broadcasting room raw bytes.", roomId, e);
        } finally {
            // 重置批处理状态
            msgBuffer.clear();
            msgCount = 0;
            cancelTimer(cancelMsgSigTimer);
            if (processingStarted) {
                resetRoomIdleTimer();
            }
        }
    }

    /**
     * 通过PushJob将批量数据广播到房间
     */
    abstract void broadcastRoom(PushService pushService, byte[] data);

    /**
     * 重置消息批次处理超时计时器
     */
    private synchronized void resetMsgSigTimer() {
        cancelTimer(cancelMsgSigTimer);
        if (!processingStarted || SHARED_SCHEDULER.isShutdown()) {
            return;
        }
        try {
            // 开启下一个消息超时自动发送计时周期
            ScheduledFuture<?> future = SHARED_SCHEDULER.schedule(this::flushBuffer, roomConfig.roomSignal, TimeUnit.SECONDS);
            cancelMsgSigTimer.set(future);
        } catch (RejectedExecutionException e) {
            log.warn("Room [{}]: Could not schedule SigTime timer, executor might be shutting down.", roomId);
        }
    }

    /**
     * 重置room空闲计时器
     */
    private synchronized void resetRoomIdleTimer() {
        // 取消room空闲关闭处理
        cancelTimer(cancelRoomIdleTimer);
        if (!processingStarted || SHARED_SCHEDULER.isShutdown()) {
            return;
        }

        if (roomConfig.roomIdle <= 0) {
            log.warn("Room [{}]: Invalid idle time configuration ({}), disabling idle timer.", roomId, roomConfig.roomIdle);
            return;
        }

        // 开启新的room空闲停止处理计时周期
        try {
            ScheduledFuture<?> future = SHARED_SCHEDULER.schedule(this::stopProcessing, roomConfig.roomIdle, TimeUnit.SECONDS);
            cancelRoomIdleTimer.set(future);
        } catch (RejectedExecutionException e) {
            log.warn("Room [{}]: Could not schedule Idle timer, executor might be shutting down.", roomId);
        }
    }

    /**
     * 取消指定的计时器
     */
    private void cancelTimer(AtomicReference<ScheduledFuture<?>> futureRef) {
        ScheduledFuture<?> future = futureRef.getAndSet(null);
        if (future != null) {
            future.cancel(false);
        }
    }
}