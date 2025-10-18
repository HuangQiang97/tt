package tiktoc.push.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.api.BroadcastCometService;
import tiktoc.common.component.ChannelProcessor;
import tiktoc.push.config.CometConfig;
import tiktoc.push.service.VideoRoomMessageService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 视频房间消息处理器
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class VideoRoomMessageServiceImpl implements VideoRoomMessageService {

    // 消息数据源队列，chanSize个队列处理
    private final List<ArrayBlockingQueue<byte[]>> videoRoomChan;
    // 消息数据源队列索引
    private final AtomicInteger pushVideoRoomIndex;
    // 队列数
    private final int chanSize;
    // 队列消费者，一个队列绑定一个消费者
    private final List<ChannelProcessor<byte[]>> processors;
    // 监控指标
    private final AtomicLong droppedMessageCount = new AtomicLong(0);
    private final AtomicLong processedMessageCount = new AtomicLong(0);

    @DubboReference(protocol = "dubbo", cluster = "broadcast", check = false, timeout = 5000)
    private BroadcastCometService broadcastCometService;

    @Autowired
    public VideoRoomMessageServiceImpl(CometConfig config) {
        this.chanSize = config.chanSize;
        this.videoRoomChan = new ArrayList<>(chanSize);
        this.pushVideoRoomIndex = new AtomicInteger(0);
        this.processors = new ArrayList<>(chanSize);

        // 消费者行为
        Consumer<byte[]> videoRoomChanConsumer = broadcastRoomReq -> {
            try {
                broadcastCometService.broadcastVideoRoom(broadcastRoomReq);
                processedMessageCount.incrementAndGet();
            } catch (Exception e) {
                log.error("Failed to broadcast video room message: {}", e.getMessage(), e);
                // 不重新抛出异常，避免影响处理器运行
            }
        };

        // 初始化每个队列和他的消费者
        for (int i = 0; i < chanSize; i++) {
            ArrayBlockingQueue<byte[]> queue = new ArrayBlockingQueue<>(config.chanCap);
            videoRoomChan.add(queue);

            ChannelProcessor<byte[]> processor =
                    new ChannelProcessor<>(queue, videoRoomChanConsumer, "video-room-chan-processor:" + i);
            processor.start();
            processors.add(processor);
        }
    }

    @Override
    public void pushVideoRoom(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return;
        }
        // round均衡放入消息队列
        int index = (pushVideoRoomIndex.incrementAndGet() & Integer.MAX_VALUE) % chanSize;
        // 消息可丢失
        boolean offered = videoRoomChan.get(index).offer(payload);
        if (!offered) {
            long dropped = droppedMessageCount.incrementAndGet();
            if (dropped % 100 == 0) {
                log.warn("Video room queue index {} is full, total dropped messages: {}", index, dropped);
            }
        }
    }

    @Override
    public void destroy() {
        log.info("Stopping all video room processors... Processed: {}, Dropped: {}",
                processedMessageCount.get(), droppedMessageCount.get());
        for (ChannelProcessor<byte[]> processor : processors) {
            stopProcessor(processor);
        }
    }

    private void stopProcessor(ChannelProcessor<byte[]> processor) {
        try {
            processor.stop();
            log.info("Stopped video room processor: {}", processor.getProcessorName());
        } catch (Exception e) {
            log.error("Failed to stop video room processor {}: {}",
                    processor.getProcessorName(), e.getMessage(), e);
        }
    }
}
