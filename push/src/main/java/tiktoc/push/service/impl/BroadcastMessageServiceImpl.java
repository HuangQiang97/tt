package tiktoc.push.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.api.BroadcastCometService;
import tiktoc.common.component.ChannelProcessor;
import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.push.config.CometConfig;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 广播消息处理器
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class BroadcastMessageServiceImpl implements tiktoc.push.service.BroadcastMessageService {
    // 消息数据源队列，广播消息数据量有限，单个队列处理
    private final ArrayBlockingQueue<BroadcastReq> broadcastChan;
    // 消息消费者
    private final ChannelProcessor<BroadcastReq> processor;
    @Value("${push.broadcast.max-retry:128}")
    private int maxRetry = 128;
    // 远程comet服务
    @DubboReference(cluster = "broadcast", check = false, timeout = 5000, protocol = "dubbo")
    private BroadcastCometService broadcastCometService;

    @Autowired
    public BroadcastMessageServiceImpl(CometConfig config) {
        this.broadcastChan = new ArrayBlockingQueue<>(config.chanCap);

        Consumer<BroadcastReq> broadcastChanConsumer = broadcastReq -> {
            try {
                broadcastCometService.broadcast(broadcastReq);
            } catch (Exception e) {
                log.error("Failed to broadcast message: {}", e.getMessage(), e);
                // 不重新抛出异常，避免影响处理器运行
            }
        };

        this.processor = new ChannelProcessor<>(broadcastChan, broadcastChanConsumer, "broadcast chan");
        processor.start();
    }

    @Override
    public void broadcast(BroadcastReq payload) {
        if (payload == null || Strings.isBlank(payload.getMsg())) {
            return;
        }

        // 广播消息不可丢失，但避免无限阻塞，增加超时机制
        int retryCount = 0;

        while (retryCount < maxRetry) {
            try {
                if (broadcastChan.offer(payload, 100, TimeUnit.MILLISECONDS)) {
                    return; // 成功放入队列
                }
                retryCount++;
                if (retryCount % 10 == 0) {
                    log.warn("Broadcast queue is full, retry count: {}/{}", retryCount, maxRetry);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while offering broadcast message", e);
                return;
            }
        }

        log.error("Failed to enqueue broadcast message after {} retries, message may be lost", maxRetry);
    }

    @Override
    public void destroy() {
        log.info("Stopping broadcast processor...");
        stopProcessor(processor);
    }

    private void stopProcessor(ChannelProcessor<BroadcastReq> processor) {
        try {
            processor.stop();
            log.info("Stopped broadcast processor: {}", processor.getProcessorName());
        } catch (Exception e) {
            log.error("Failed to stop broadcast processor {}: {}",
                    processor.getProcessorName(), e.getMessage(), e);
        }
    }
}
