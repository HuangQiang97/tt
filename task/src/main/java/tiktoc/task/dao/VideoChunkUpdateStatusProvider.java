package tiktoc.task.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.video.ChunkStatusUpdate;

import java.util.concurrent.CompletableFuture;

/**
 * 跟新每个视频块的处理状态到消息队列
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class VideoChunkUpdateStatusProvider extends BaseMqProvider<ChunkStatusUpdate> {


    @Autowired
    public VideoChunkUpdateStatusProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(ChunkStatusUpdate payload) {
        return payload.getChunkId();
    }

    @Override
    public CompletableFuture<org.springframework.kafka.support.SendResult<String, Object>> send(ChunkStatusUpdate payload) {
        String topic = MqTopic.CHUNK_UPDATE_STATUS_TOPIC;
        return sendMsg(topic, payload);
    }
}