package tiktoc.post.dao;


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
import tiktoc.common.component.MemberFilter;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.common.BloomFilterEvent;


/**
 * 用户点赞过滤器重建事件消费者
 *
 * @author huangqiang
 */

@Slf4j
@Component
public class PostLikeFilterEventConsumer {
    private final MemberFilter likeFilter;

    @Autowired
    public PostLikeFilterEventConsumer(MemberFilter followFilter) {
        this.likeFilter = followFilter;
    }

    // 通过 RetryableTopic 实现自动重试和死信队列 (DLT)
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.BF_FILTER_UPDATE_EVENT_TOPIC,
            groupId = "like-filter-event-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, BloomFilterEvent> dataRecord, Acknowledgment acknowledgment) {
        log.info("Received follow event: topic={}, partition={}, offset={}, key={}, value={}",
                dataRecord.topic(), dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());

        BloomFilterEvent event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event, skipping processing");
            acknowledgment.acknowledge();
            return;
        }
        if (event.getFilterType() != BloomFilterEvent.FilterType.LIKE) {
            return;
        }
        likeFilter.update(event);
        acknowledgment.acknowledge();
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.BF_FILTER_UPDATE_EVENT_TOPIC + ".DLT", groupId = "like-filter-event-consumer-group-dlt")
    public void filterEventDltListen(ConsumerRecord<String, BloomFilterEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
