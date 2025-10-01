package tiktoc.post.dao;


import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.post.service.PostCacheService;
import tiktoc.post.service.PostCounterService;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 发布帖子事件消费者，用于保存内容、更新发布者发件箱、帖子内容缓存和帖子互动计数器
 */
@Slf4j
@Component
public class PostPublishEventCacheConsumer {

    private final PostCounterService postCounterService;
    private final PostCacheService cacheService;
    @DubboReference(
            interfaceClass = FollowCacheService.class,
            version = "1.0.0",
            timeout = 5000,
            check = false,
            retries = 2,
            group = "default"
    )
    private FollowCacheService followCacheService;

    @Autowired
    public PostPublishEventCacheConsumer(PostCounterService userPostCounterService, PostCacheService cacheService) {
        this.postCounterService = userPostCounterService;
        this.cacheService = cacheService;
    }

    // 通过 RetryableTopic 实现自动重试和死信队列 (DLT)
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.POST_CREATION_TOPIC,
            groupId = "post-publish-event-cache-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumePostCreatedEvent(ConsumerRecord<String, PostPublish> dataRecord, Acknowledgment acknowledgment) {
        PostPublish event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event");
            acknowledgment.acknowledge();
            return;
        }

        // 更新用户发帖状态
        postCounterService.createPostInteractionCounter(event);
        // 更新发件箱本地缓存
        if (followCacheService.isHotMember(event.getMemberId())) {
            updateLocalOutboxCache(event);
        }
        acknowledgment.acknowledge();
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.POST_CREATION_TOPIC + ".DLT", groupId = "post-publish-event-cache-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, PostPublish> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

    /**
     * 更新本地发件箱缓存 - 修正：避免死循环，添加重试限制
     */
    private void updateLocalOutboxCache(PostPublish dto) {
        Long memberId = dto.getMemberId();
        String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;

        int maxRetries = 3;
        int retryCount = 0;

        while (retryCount < maxRetries) {
            try {
                // 最新发件箱内容
                List<PostPublish> outbox = cacheService.outboxPostFromRedis(memberId);

                // 计算本地发件箱hash - 修正：使用与发布服务一致的计算方式
                int localOutboxHash = Objects.hash(outbox.stream()
                        .map(PostPublish::getId)
                        .collect(Collectors.toList()));

                // redis发件箱hash
                int redisOutboxHash = cacheService.outboxPostHashFromRedis(memberId);

                // 相等则不需要更新发件箱
                if (localOutboxHash == redisOutboxHash) {
                    // 更新本地缓存
                    JdHotKeyStore.smartSet(outboxKey, outbox);

                    // 将内容单独保存一份，用于单独查询某个post的场景
                    outbox.forEach(post -> {
                        String postKey = CacheKeyPrefix.POST_CONTENT_PREFIX + post.getId();
                        JdHotKeyStore.smartSet(postKey, post);
                    });

                    log.debug("成功更新用户 {} 的本地发件箱缓存", memberId);
                    return;
                }

                retryCount++;
                if (retryCount < maxRetries) {
                    log.warn("用户 {} 发件箱版本不一致，第 {} 次重试。本地hash: {}, Redis hash: {}",
                            memberId, retryCount, localOutboxHash, redisOutboxHash);
                    // 短暂等待后重试
                    Thread.sleep(100L * retryCount);
                }
            } catch (Exception e) {
                log.error("更新用户 {} 本地发件箱缓存失败，第 {} 次重试", memberId, retryCount + 1, e);
                retryCount++;
                if (retryCount < maxRetries) {
                    try {
                        Thread.sleep(200L * retryCount);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        log.error("更新本地缓存时被中断", ie);
                        return;
                    }
                }
            }
        }

        log.error("更新用户 {} 本地发件箱缓存失败，已达到最大重试次数 {}", memberId, maxRetries);
    }
}
