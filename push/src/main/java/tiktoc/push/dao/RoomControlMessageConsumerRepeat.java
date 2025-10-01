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
import tiktoc.common.dto.message.RoomCtlReq;
import tiktoc.push.service.PushService;

import java.util.List;


/**
 * 重复的房间控制消息消费者，两个消费者组消费同一个消息，用户收到两次消息，
 * 保证控制信令不丢失，在用户侧通过幂等键去重
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class RoomControlMessageConsumerRepeat {
    private final PushService pushService;

    @Autowired
    public RoomControlMessageConsumerRepeat(PushService pushService) {
        this.pushService = pushService;
    }


    @KafkaListener(
            topics = MqTopic.ROOM_CTL_TOPIC,
            groupId = "room-batch-control-message-consumer-repeat-group",
            containerFactory = "batchKafkaListenerContainerFactory"
    )
    public void consumeRoomControl(List<RoomCtlReq> messages,
                                   Acknowledgment acknowledgment,
                                   @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                                   @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions) {
        try {
            log.info("BATCH: Received {} Video Messages from topic: {}, partitions: {}",
                    messages.size(), topic, partitions);

            // 批量处理消息
            pushService.consumeRoomCtl(messages);

            // 手动提交offset
            acknowledgment.acknowledge();
            log.debug("BATCH: Successfully processed and acknowledged {} messages", messages.size());

        } catch (Exception e) {
            log.error("BATCH: Error processing video messages", e);
            // 不调用acknowledge()，让消息重试
            throw e;
        }
    }

    @KafkaListener(
            topics = MqTopic.ROOM_CTL_TOPIC + ".DLT",
            groupId = "room-batch-control-message-consumer-repeat-group-dlt"
    )
    public void roomControlMessageDltListen(ConsumerRecord<String, RoomCtlReq> dataRecord) {
        log.error("Received room control message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
