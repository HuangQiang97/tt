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
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.post.service.PostPushService;

/**
 * 发布帖子事件消费者，用于将非热门用户的帖子推送到关注者
 */
@Slf4j
@Component
public class PostPublishEventPushConsumer {
    private final PostPushService pushService;


    @Autowired
    public PostPublishEventPushConsumer(PostPushService pushService) {
        this.pushService = pushService;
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
            groupId = "post-publish-event-push-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumePostCreatedEvent(ConsumerRecord<String, PostPublish> dataRecord, Acknowledgment acknowledgment) {
        PostPublish event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event");
            acknowledgment.acknowledge();
            return;
        }
        pushService.pushPost(event);
        acknowledgment.acknowledge();
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.POST_CREATION_TOPIC + ".DLT", groupId = "post-publish-event-push-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, PostPublish> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}
