package tiktoc.message.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.BroadcastLiveRoomReq;

import java.util.concurrent.CompletableFuture;

/**
 * 推送直播消息
 */
@Slf4j
@Component
public class LiveRoomMessageProvider extends BaseMqProvider<BroadcastLiveRoomReq> {

    @Autowired
    public LiveRoomMessageProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(BroadcastLiveRoomReq payload) {
        return payload.getRoom();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(BroadcastLiveRoomReq payload) {
        String topic = MqTopic.LIVE_ROOM_PUSH_MESSAGE_TOPIC;
        return sendMsg(topic, payload);
    }
}
