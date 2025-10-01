package tiktoc.task.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.video.ChunkProcessResult;

import java.util.concurrent.CompletableFuture;

/**
 * 投递视频块处理结果到消息队列
 *
 * @author huangqiang
 * @version 1.0
 */

@Slf4j
@Service
public class VideoChunkProcessResultProvider extends BaseMqProvider<ChunkProcessResult> {

    @Autowired
    public VideoChunkProcessResultProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(ChunkProcessResult payload) {
        return payload.getChunkId();
    }

    @Override
    public CompletableFuture<org.springframework.kafka.support.SendResult<String, Object>> send(ChunkProcessResult payload) {
        String topic = MqTopic.CHUNK_PROCESS_COMPLETE_TOPIC;
        return sendMsg(topic, payload);
    }

}