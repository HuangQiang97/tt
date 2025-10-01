package tiktoc.push.dao;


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
import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.push.service.PushService;

/**
 * 重复的房广播消息消费者，两个消费者组消费同一个消息，用户收到两次消息，
 * 保证广播消息不丢失，在用户侧通过幂等键去重
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class BroadcastMessageConsumerRepeat {
    private final PushService pushService;

    @Autowired
    public BroadcastMessageConsumerRepeat(PushService pushService) {
        this.pushService = pushService;
    }

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.BROADCAST_MESSAGE_TOPIC,
            groupId = "broadcast-message-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeBroadcast(ConsumerRecord<String, BroadcastReq> dataRecord, Acknowledgment acknowledgment) {
        try {
            BroadcastReq message = dataRecord.value();
            log.debug("Received Broadcast All Message: {}", message);
            pushService.consumeBroadcastMessage(message);
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("BATCH: Error processing video messages", e);
            // 不调用acknowledge()，让消息重试
            throw e;
        }
    }

    @KafkaListener(
            topics = MqTopic.BROADCAST_MESSAGE_TOPIC + ".DLT",
            groupId = "broadcast-message-consumer-group-dlt"
    )
    public void broadcastMessageDltListen(ConsumerRecord<String, BroadcastReq> dataRecord) {
        log.error("Received broadcast message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
