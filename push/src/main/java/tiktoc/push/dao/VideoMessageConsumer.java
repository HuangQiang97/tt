package tiktoc.push.dao;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.BroadcastVideoRoomReq;
import tiktoc.push.service.PushService;

import java.util.List;

/**
 * 视频消息消费者
 * 数据流：message-srv-> mq->pushJob->room->pushJob->cometAgent->comet-srv
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class VideoMessageConsumer {
    private final PushService pushService;

    @Autowired
    public VideoMessageConsumer(PushService pushService) {
        this.pushService = pushService;
    }

    // 批量消费方法 - 移除@RetryableTopic注解
    @KafkaListener(topics = MqTopic.VIDEO_ROOM_PUSH_MESSAGE_TOPIC,
            groupId = "video-batch-message-consumer-group",
            containerFactory = "batchKafkaListenerContainerFactory")
    public void consumeBatchVideoMessages(List<BroadcastVideoRoomReq> messages,
                                          Acknowledgment acknowledgment,
                                          @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                                          @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions) {
        try {
            log.info("BATCH: Received {} Video Messages from topic: {}, partitions: {}",
                    messages.size(), topic, partitions);

            // 批量处理消息
            pushService.consumeVideoRoomMessage(messages);

            // 手动提交offset
            acknowledgment.acknowledge();
            log.debug("BATCH: Successfully processed and acknowledged {} messages", messages.size());

        } catch (Exception e) {
            log.error("BATCH: Error processing video messages", e);
            // 不调用acknowledge()，让消息重试
            throw e;
        }
    }


    @KafkaListener(topics = MqTopic.VIDEO_ROOM_PUSH_MESSAGE_TOPIC + ".DLT",
            groupId = "video-message-consumer-group-dlt")
    public void videoMessageDltListen(ConsumerRecord<String, BroadcastVideoRoomReq> dataRecord) {
        log.error("Received video message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
