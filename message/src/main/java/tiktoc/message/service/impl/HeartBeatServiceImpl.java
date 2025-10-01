package tiktoc.message.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.redisson.api.RDelayedQueue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.api.HeartBeatService;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.HeartBeatDto;
import tiktoc.common.exception.ApiException;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 心跳检查服务入口
 *
 * @author huangqiang 2025/5/6 下午9:38
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@DubboService
@Service
public class HeartBeatServiceImpl implements HeartBeatService {
    // 心跳检查数据源
    private final List<RDelayedQueue<HeartBeatDto>> delayedQueues;
    // 队列索引
    private final AtomicInteger queueIndex;
    private final int queueSize;
    @Value("${online.max-heartbeat}")
    private long maxHeartbeat;

    @Autowired
    public HeartBeatServiceImpl(List<RDelayedQueue<HeartBeatDto>> delayedQueues) {
        if (delayedQueues == null || delayedQueues.isEmpty()) {
            log.info("DelayedTaskProducer initialized with empty delayed queues.");
            throw new ApiException(ResultCode.EMPTY_HEARTBEAT_QUEUE);
        }
        this.delayedQueues = delayedQueues;
        this.queueIndex = new AtomicInteger(0);
        this.queueSize = delayedQueues.size();
        log.info("DelayedTaskProducer initialized with {} delayed queues.", queueSize);
    }

    @Override
    public void addHeartBeat(HeartBeatDto heartBeatDto) {
        if (heartBeatDto.getMemberId() == null || heartBeatDto.getPlatformKey() == null || heartBeatDto.getCometId() == null) {
            log.error("updateHeartBeat error, data={}", heartBeatDto);
            return;
        }
        // 选择要加入的延迟队列
        int selectedIndex = this.queueIndex.getAndIncrement() % queueSize;
        if (selectedIndex < 0) {
            selectedIndex = (selectedIndex + queueSize) % queueSize;
            this.queueIndex.set(selectedIndex + 1);
        }

        RDelayedQueue<HeartBeatDto> selectedQueue = delayedQueues.get(selectedIndex);
        // 加入队列
        selectedQueue.offer(heartBeatDto, maxHeartbeat, TimeUnit.SECONDS);
    }
}