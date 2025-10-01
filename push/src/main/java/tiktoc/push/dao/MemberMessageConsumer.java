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
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.push.service.PushService;

import java.util.List;

/**
 * 成员更新消息消费者
 * 数据流：message-srv-> mq->pushJob->cometAgent->comet-srv
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class MemberMessageConsumer {
    private final PushService pushService;

    @Autowired
    public MemberMessageConsumer(PushService pushService) {
        this.pushService = pushService;
    }


    @KafkaListener(
            topics = MqTopic.MEMBER_PUSH_MESSAGE_TOPIC,
            groupId = "member-batch-message-consumer-group",
            containerFactory = "batchKafkaListenerContainerFactory"
    )
    public void consumeMembersUpdate(List<PushMembersReq> messages,
                                     Acknowledgment acknowledgment,
                                     @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                                     @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions) {
        try {
            log.info("BATCH: Received {} Video Messages from topic: {}, partitions: {}",
                    messages.size(), topic, partitions);

            // 批量处理消息
            pushService.consumeMemberMessage(messages);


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
            topics = MqTopic.MEMBER_PUSH_MESSAGE_TOPIC + ".DLT",
            groupId = "member-batch-message-consumer-group-dlt"
    )
    public void memberMessageDltListen(ConsumerRecord<String, PushMembersReq> dataRecord) {
        log.error("Received member message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
