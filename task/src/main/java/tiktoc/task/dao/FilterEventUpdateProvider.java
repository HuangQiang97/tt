package tiktoc.task.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.common.BloomFilterEvent;

import java.util.concurrent.CompletableFuture;

/**
 * post点赞/用户关注布隆过滤器更新事件提供者
 *
 * @author huangqiang 2025/5/19 上午11:30
 * @version 1.0
 * @since 1.0
 */

@Slf4j
@Component
public class FilterEventUpdateProvider extends BaseMqProvider<BloomFilterEvent> {


    @Autowired
    public FilterEventUpdateProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(BloomFilterEvent payload) {
        return payload.getFilterType() + ":" + payload.getFilterName();
    }

    @Override
    public CompletableFuture<org.springframework.kafka.support.SendResult<String, Object>> send(BloomFilterEvent payload) {
        String topic = MqTopic.BF_FILTER_UPDATE_EVENT_TOPIC;
        return sendMsg(topic, payload);
    }
}