package tiktoc.follow.dao;


import lombok.extern.slf4j.Slf4j;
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
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.follow.FollowEvent;

/**
 * 消费关注事件，更新缓冲中关注关系相关数据
 *
 * @author huangqiang 2025/5/18 下午7:19
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class FollowEventCacheConsumer {

    private final FollowCacheService followCacheService;

    @Autowired
    public FollowEventCacheConsumer(
            FollowCacheService followCacheService) {
        this.followCacheService = followCacheService;
    }

    // 通过 RetryableTopic 实现自动重试和死信队列
    @RetryableTopic(
            attempts = "4", // 最多尝试4次 (1次原始 + 3次重试)
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000), // 退避策略：1s, 2s, 4s (��大5s)
            include = {DataAccessException.class, NonTransientDataAccessException.class}, // 指定哪些异常触发重试
            // exclude = {DeserializationException.class}, // 指定哪些异常不触发重试，直接进DLT
            dltStrategy = DltStrategy.FAIL_ON_ERROR, // 当所有重试失败后，消息进入DLT且不抛异常给容器
            // dltTopicSuffix = ".DLT", // DLT topic 后缀
            // topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE, // 重试topic命名策略
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = MqTopic.MEMBER_FOLLOW_EVENT_TOPIC,
            groupId = "follow-event-cache-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeCacheFollowEvent(ConsumerRecord<String, FollowEvent> dataRecord, Acknowledgment acknowledgment) {
        log.info("Received follow event: topic={}, partition={}, offset={}, key={}, value={}",
                dataRecord.topic(), dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());

        FollowEvent event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event, skipping processing");
            acknowledgment.acknowledge();
            return;
        }

        Long fromId = event.getFromId();
        Long toId = event.getToId();

        try {
            if (event.getActionType() == FollowEvent.ActionType.UNFOLLOW) {
                // 处理取消关注事件
                followCacheService.unFollow(fromId, toId);
            } else if (event.getActionType() == FollowEvent.ActionType.FOLLOW) {
                // 处理关注事件
                followCacheService.follow(fromId, toId);
            } else {
                log.warn("Unknown action type: {}", event.getActionType());
                acknowledgment.acknowledge();
                return; // 忽略未知操作类型
            }
            log.info("Successfully processed follow event: fromId={}, toId={}, action={}",
                    fromId, toId, event.getActionType());
            acknowledgment.acknowledge();
        } catch (Exception e) {
            // 其他非DataAccessException的运行时异常，会被RetryableTopic捕获
            log.error("Unhandled exception during processing follow event: {}", event, e);
            // 重新抛出，让 @RetryableTopic 机制处理
            throw e;
        }
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.MEMBER_FOLLOW_EVENT_TOPIC + ".DLT", groupId = "follow-event-cache-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, FollowEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}