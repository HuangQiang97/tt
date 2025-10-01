package tiktoc.message.dao;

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
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.BroadcastVideoRoomReq;
import tiktoc.mbg.mapper.MmsBulletMessageMapper;
import tiktoc.mbg.model.MmsBulletMessage;

import java.util.List;

/**
 * 持久化弹幕消息
 */
@Slf4j
@Component
public class VideoRoomMessageSaveConsumer {

    private final MmsBulletMessageMapper bulletMessageMapper;

    @Autowired
    public VideoRoomMessageSaveConsumer(MmsBulletMessageMapper bulletMessageMapper) {
        this.bulletMessageMapper = bulletMessageMapper;
    }

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(topics = MqTopic.VIDEO_ROOM_PUSH_MESSAGE_TOPIC, groupId = "bullet-message-database-save-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void consumeBatch(List<BroadcastVideoRoomReq> messages) {
        for (BroadcastVideoRoomReq payload : messages) {
            MmsBulletMessage message = new MmsBulletMessage();
            message.setId(payload.getUuid());
            message.setRoomId(Long.valueOf(payload.getRoom()));
            message.setMemberId(payload.getMemberId());
            message.setContent(payload.getMsg());
            message.setMessageAt(payload.getSendAt());
            message.setCreateTime(payload.getCreateAt());
            bulletMessageMapper.insert(message);

        }
    }

    @KafkaListener(topics = MqTopic.VIDEO_ROOM_PUSH_MESSAGE_TOPIC + ".DLT", groupId = "bullet-message-database-save-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, BroadcastVideoRoomReq> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}
