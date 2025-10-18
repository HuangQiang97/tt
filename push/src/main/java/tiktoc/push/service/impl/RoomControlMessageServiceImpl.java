package tiktoc.push.service.impl;


import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.dubbo.rpc.RpcContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.api.RouterCometService;
import tiktoc.common.component.ChannelProcessor;
import tiktoc.common.constant.DubboRouterKey;
import tiktoc.common.dto.message.RoomCtlReq;
import tiktoc.push.config.CometConfig;
import tiktoc.push.service.RoomControlMessageService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 房间控制消息处理器
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class RoomControlMessageServiceImpl implements RoomControlMessageService {

    // 消息数据源队列，chanSize个队列处理
    private final List<ArrayBlockingQueue<RoomCtlReq>> roomCtlChan;
    // 消息数据源队列索引
    private final AtomicInteger pushRoomCtlIndex;
    // 队列数
    private final int chanSize;
    // 队列消费者，一个队列绑定一个消费者
    private final List<ChannelProcessor<RoomCtlReq>> processors;
    // 监控指标
    private final AtomicLong droppedMessageCount = new AtomicLong(0);
    private final AtomicLong processedMessageCount = new AtomicLong(0);
    @Value("${push.broadcast.max-retry:128}")
    private int maxRetry = 128;
    @DubboReference(protocol = "dubbo", check = false)
    private RouterCometService routerCometService;

    @Autowired
    public RoomControlMessageServiceImpl(CometConfig config) {
        this.chanSize = config.chanSize;
        this.roomCtlChan = new ArrayList<>(chanSize);
        this.pushRoomCtlIndex = new AtomicInteger(0);
        this.processors = new ArrayList<>(chanSize);

        // 消费者行为
        Consumer<RoomCtlReq> roomCtlChanConsumer = roomCtl -> {
            try {
                // 使用 RpcContext.getContext() 并在调用前设置
                RpcContext.getContext().setAttachment(DubboRouterKey.TARGET_SERVER_ID_KEY, roomCtl.getServerId());
                routerCometService.roomOps(roomCtl);
                processedMessageCount.incrementAndGet();
            } catch (Exception e) {
                log.error("Failed to send room control message: {}", e.getMessage(), e);
                // 不重新抛出异常，避免影响处理器运行
            } finally {
                // 清理 RpcContext，避免影响后续调用
                RpcContext.getContext().clearAttachments();
            }
        };

        // 初始化每个队列和他的消费者
        for (int i = 0; i < chanSize; i++) {
            ArrayBlockingQueue<RoomCtlReq> queue = new ArrayBlockingQueue<>(config.chanCap);
            roomCtlChan.add(queue);

            ChannelProcessor<RoomCtlReq> processor =
                    new ChannelProcessor<>(queue, roomCtlChanConsumer, "room-ctl-chan-processor:" + i);
            processor.start();
            processors.add(processor);
        }
    }

    @Override
    public void roomCtl(RoomCtlReq payload) {
        if (payload == null || payload.getOps() == null) {
            return;
        }

        // 控制指令不可丢失，但避免无限阻塞
        int startIndex = (pushRoomCtlIndex.incrementAndGet() & Integer.MAX_VALUE) % chanSize;
        int retryCount = 0;

        while (retryCount < maxRetry) {
            int index = (startIndex + retryCount) % chanSize;
            try {
                if (roomCtlChan.get(index).offer(payload, 10, TimeUnit.MILLISECONDS)) {
                    return; // 成功放入队列
                }
                retryCount++;
                if (retryCount % 100 == 0) {
                    log.warn("Room control queue {} is full, retry count: {}/{}", index, retryCount, maxRetry);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while offering room control message", e);
                return;
            }
        }

        long dropped = droppedMessageCount.incrementAndGet();
        log.error("Failed to enqueue room control message after {} retries, total dropped: {}", maxRetry, dropped);
    }

    @Override
    public void destroy() {
        log.info("Stopping all room control processors... Processed: {}, Dropped: {}",
                processedMessageCount.get(), droppedMessageCount.get());
        for (ChannelProcessor<RoomCtlReq> processor : processors) {
            stopProcessor(processor);
        }
    }

    private void stopProcessor(ChannelProcessor<RoomCtlReq> processor) {
        try {
            processor.stop();
            log.info("Stopped room control processor: {}", processor.getProcessorName());
        } catch (Exception e) {
            log.error("Failed to stop room control processor {}: {}",
                    processor.getProcessorName(), e.getMessage(), e);
        }
    }
}
