package tiktoc.common.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

/**
 * MQ 生产者模板
 */
@Slf4j
public abstract class BaseMqProvider<T> {


    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;


    protected BaseMqProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    protected CompletableFuture<SendResult<String, Object>> sendMsg(String topic, T payload) {
        String key = buildSelectKey(payload);
        CompletableFuture<SendResult<String, Object>> future;
        if (key != null) {
            future = kafkaTemplate.send(topic, key, payload);
        } else {
            future = kafkaTemplate.send(topic, payload);
        }

        future.whenComplete((result, ex) -> {
            String payloadJson = toJsonSafe(payload);
            if (ex != null) {
                log.error("Error sending message to Kafka topic [{}], key [{}]. Payload: {}. Error: {}",
                        topic,
                        key,
                        payloadJson,
                        ex.getMessage(),
                        ex);
            }
        });
        return future;
    }

    private String toJsonSafe(T payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.warn("Could not serialize payload to JSON for logging: {}", payload.getClass().getName(), e);
            return payload.toString();
        }
    }

    /**
     * 分区路由key
     */
    public abstract String buildSelectKey(T payload);

    public abstract CompletableFuture<SendResult<String, Object>> send(T message);
}