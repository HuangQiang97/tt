package tiktoc.leaderboard.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.leaderboard.dto.RankUpdateEvent;

import java.util.concurrent.CompletableFuture;

/**
 * 更新榜单事件生产者
 */
@Slf4j
@Component
public class RankUpdateEventProvider extends BaseMqProvider<RankUpdateEvent> {


    @Autowired
    public RankUpdateEventProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(RankUpdateEvent payload) {
        return payload.getLeaderboardKey();
    }

    @Override
    public CompletableFuture<SendResult<String, Object>> send(RankUpdateEvent payload) {
        String topic = MqTopic.UPDATE_RANK_EVENT_TOPIC;
        return sendMsg(topic, payload);
    }
}
