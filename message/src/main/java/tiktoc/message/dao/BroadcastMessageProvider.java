package tiktoc.message.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.message.BroadcastReq;

import java.util.concurrent.CompletableFuture;

/**
 * 发送全体广播消息
 */
@Slf4j
@Component
public class BroadcastMessageProvider extends BaseMqProvider<BroadcastReq> {

    @Autowired
    public BroadcastMessageProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(BroadcastReq payload) {
        return null;
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(BroadcastReq payload) {
        String topic = MqTopic.BROADCAST_MESSAGE_TOPIC;
        return sendMsg(topic, payload);
    }
}
