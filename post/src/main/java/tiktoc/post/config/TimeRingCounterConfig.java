package tiktoc.post.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.component.TimeRingCounter;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.service.RedisService;
import tiktoc.post.component.PostCounterConsumer;
import tiktoc.post.service.PostDatabaseService;

/**
 * 时间环计数器配置
 *
 * @author huangqiang
 */
@Configuration
public class TimeRingCounterConfig {
    @Value("${time-ring-counter.ring-size}")
    private int RING_SIZE;
    @Value("${time-ring-counter.consumer-threads}")
    private int CONSUMER_THREADS;

    /**
     * 点赞计数器消费者
     */
    @Bean("likeCounterConsumer")
    public PostCounterConsumer likeCounterConsumer(RedisService redisService, PostDatabaseService databaseService) {
        return new PostCounterConsumer(redisService, PostInteractionDto.InteractionType.LIKE, databaseService);
    }

    /**
     * 浏览计数器消费者
     */
    @Bean("viewCounterConsumer")
    public PostCounterConsumer viewCounterConsumer(RedisService redisService, PostDatabaseService databaseService) {
        return new PostCounterConsumer(redisService, PostInteractionDto.InteractionType.VIEW, databaseService);
    }

    /**
     * 评论计数器消费者
     */
    @Bean("commentCounterConsumer")
    public PostCounterConsumer commentCounterConsumer(RedisService redisService, PostDatabaseService databaseService) {
        return new PostCounterConsumer(redisService, PostInteractionDto.InteractionType.COMMENT, databaseService);
    }

    /**
     * 转发计数器消费者
     */
    @Bean("forwardCounterConsumer")
    public PostCounterConsumer forwardCounterConsumer(RedisService redisService, PostDatabaseService databaseService) {
        return new PostCounterConsumer(redisService, PostInteractionDto.InteractionType.FORWARD, databaseService);
    }

    /**
     * 浏览时间环计数器
     */
    @Bean("viewTimeCounter")
    public TimeRingCounter viewTimeCounter(@Qualifier("viewCounterConsumer") PostCounterConsumer viewCounterConsumer) {
        return new TimeRingCounter("viewTimeCounter", RING_SIZE, CONSUMER_THREADS, viewCounterConsumer);
    }

    /**
     * 点赞时间环计数器
     */
    @Bean("likeTimeCounter")
    public TimeRingCounter likeTimeCounter(@Qualifier("likeCounterConsumer") PostCounterConsumer likeCounterConsumer) {
        return new TimeRingCounter("likeTimeCounter", RING_SIZE, CONSUMER_THREADS, likeCounterConsumer);
    }

    /**
     * 评论时间环计数器
     */
    @Bean("commentTimeCounter")
    public TimeRingCounter commentTimeCounter(@Qualifier("commentCounterConsumer") PostCounterConsumer commentPostCounterConsumer) {
        return new TimeRingCounter("commentTimeCounter", RING_SIZE, CONSUMER_THREADS, commentPostCounterConsumer);
    }

    /**
     * 转发时间环计数器
     */
    @Bean("forwardTimeCounter")
    public TimeRingCounter forwardTimeCounter(@Qualifier("forwardCounterConsumer") PostCounterConsumer forwardPostCounterConsumer) {
        return new TimeRingCounter("forwardTimeCounter", RING_SIZE, CONSUMER_THREADS, forwardPostCounterConsumer);
    }


}
