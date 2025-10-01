package tiktoc.message.config;


import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingDeque;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.HeartBeatDto;
import tiktoc.common.exception.ApiException;

import java.util.ArrayList;
import java.util.List;

/**
 * redisson配置类，配置在线状态更新队列
 *
 * @author huangqiang 2025/5/6 下午10:10
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Configuration
public class RedissonConfig {

    @Value("${online.n-queue}")
    private int QUEUE_COUNT;
    @Value("${online.queue-name}")
    private String QUEUE_PREFIX;

    /**
     * 动态创建N个目标阻塞队列，在线事件入口
     */
    @Bean
    public List<RBlockingDeque<HeartBeatDto>> enterQueues(RedissonClient redissonClient) {
        List<RBlockingDeque<HeartBeatDto>> queues = new ArrayList<>();
        for (int i = 0; i < QUEUE_COUNT; i++) {
            queues.add(redissonClient.getBlockingDeque(QUEUE_PREFIX + i, new JsonJacksonCodec(HeartBeatDto.class.getClassLoader())));
        }
        log.info("Created {} blocking deque for online heartbeats", QUEUE_COUNT);
        return queues;
    }

    /**
     * 动态创建N个延迟队列,在线事件出口
     */
    @Bean
    public List<RDelayedQueue<HeartBeatDto>> exitQueues(RedissonClient redissonClient, List<RBlockingDeque<HeartBeatDto>> destinationQueues) {
        if (destinationQueues.size() != QUEUE_COUNT) {
            log.error("The number of destination queues does not match the configured queue count: expected {}, got {}", QUEUE_COUNT, destinationQueues.size());
            throw new ApiException(ResultCode.ILLEGAL_PARAMETER);
        }
        List<RDelayedQueue<HeartBeatDto>> queues = new ArrayList<>();
        for (int i = 0; i < QUEUE_COUNT; i++) {
            RDelayedQueue<HeartBeatDto> delayedQueue = redissonClient.getDelayedQueue(destinationQueues.get(i));
            queues.add(delayedQueue);
        }
        log.info("Created {} delayed queues for online heartbeats", QUEUE_COUNT);
        return queues;
    }
}
