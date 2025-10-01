package tiktoc.follow.dao;


import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.follow.FollowEvent;
import tiktoc.common.util.FollowUtil;

import java.util.concurrent.CompletableFuture;

/**
 * 关注事件生产者
 *
 * @author huangqiang 2025/5/18 下午4:16
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class FollowEventProvider extends BaseMqProvider<FollowEvent> {

    @Autowired
    public FollowEventProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(FollowEvent payload) {
        if (payload.getFromId().compareTo(payload.getToId()) < 0) {
            return FollowUtil.buildFollowKey(payload.getFromId(), payload.getToId());
        }
        return FollowUtil.buildFollowKey(payload.getToId(), payload.getFromId());
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(FollowEvent payload) {
        // 使用事件中的 from 及 to 中较小作为 key，可以让同一对用户操作消息路由到同一个分区，通过队列内消息有序保证关注状态修改序列化
        String topic = MqTopic.MEMBER_FOLLOW_EVENT_TOPIC;
        return sendMsg(topic, payload);
    }

}