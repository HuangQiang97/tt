package tiktoc.message.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.PushMembersReq;

import java.util.concurrent.CompletableFuture;

/**
 * 发送用户私信消息
 */
@Slf4j
@Component
public class PrivateMessageProvider extends BaseMqProvider<PushMembersReq> {

    @Autowired
    public PrivateMessageProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(PushMembersReq payload) {
        return payload.getServerId();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(PushMembersReq payload) {
        String topic = MqTopic.MEMBER_PUSH_MESSAGE_TOPIC;
        return sendMsg(topic, payload);
    }
}
