package tiktoc.post.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.post.PostInteractionDto;

import java.util.concurrent.CompletableFuture;

/**
 * Post交互事件生产者
 */
@Slf4j
@Component
public class PostInteractionProvider extends BaseMqProvider<PostInteractionDto> {


    @Autowired
    public PostInteractionProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(PostInteractionDto payload) {
        return payload.getMemberId().toString();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(PostInteractionDto payload) {
        String topic = MqTopic.MEMBER_POST_INTERACTION_TOPIC;
        return sendMsg(topic, payload);
    }
}
