package tiktoc.follow.dao;


import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.common.BloomFilterEvent;


/**
 * 用户关注布隆过滤器重建事件消费者
 *
 * @author huangqiang 2025/5/18 下午7:19
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class FollowFilterEventConsumer {

    private final MemberFilter followFilter;

    @Autowired
    public FollowFilterEventConsumer(
            MemberFilter followFilter) {
        this.followFilter = followFilter;
    }


    // 通过 RetryableTopic 实现自动重试和死信队列 (DLT)
    @RetryableTopic(
            attempts = "4", // 最多尝试3次 (1次原始 + 3次重试)
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000), // 退避策略：1s, 2s, 4s (最大5s)
            include = {DataAccessException.class, NonTransientDataAccessException.class}, // 指定哪些异常触发重试
            // exclude = {DeserializationException.class}, // 指定哪些异常不触发重试，直接进DLT
            dltStrategy = DltStrategy.FAIL_ON_ERROR, // 当所有重试失败后，消息进入DLT且不抛异常给容器
            // dltTopicSuffix = ".DLT", // DLT topic 后缀
            // topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE, // 重试topic命名策略
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = MqTopic.BF_FILTER_UPDATE_EVENT_TOPIC,
            groupId = "follow-filter-update-event-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onMessage(BloomFilterEvent event) {
        if (event.getFilterType() != BloomFilterEvent.FilterType.FOLLOW) {
            return;
        }
        followFilter.update(event);
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.BF_FILTER_UPDATE_EVENT_TOPIC + ".DLT", groupId = "follow-filter-update-event-consumer-group-dlt")
    public void filterEventDltListen(ConsumerRecord<String, BloomFilterEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}