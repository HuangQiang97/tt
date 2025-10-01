package tiktoc.message.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.RoomCtlReq;

import java.util.concurrent.CompletableFuture;


/**
 * 房间控制信令
 */
@Slf4j
@Component
public class RoomCtlEventProvider extends BaseMqProvider<RoomCtlReq> {

    @Autowired
    public RoomCtlEventProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(RoomCtlReq payload) {
        return payload.getRoom();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(RoomCtlReq payload) {
        String topic = MqTopic.ROOM_CTL_TOPIC;
        return sendMsg(topic, payload);
    }
}
