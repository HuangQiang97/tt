package tiktoc.post.dao;


import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.post.PostPublish;

import java.util.concurrent.CompletableFuture;

/**
 * 发布帖子事件生产者
 */
@Slf4j
@Component
public class PostPublishEventProvider extends BaseMqProvider<PostPublish> {

    @Autowired
    public PostPublishEventProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    /**
     * 按照postId路由队列
     */
    @Override
    public String buildSelectKey(PostPublish payload) {
        return payload.getId().toString();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(PostPublish payload) {
        String topic = MqTopic.POST_CREATION_TOPIC;
        return sendMsg(topic, payload);
    }

}
