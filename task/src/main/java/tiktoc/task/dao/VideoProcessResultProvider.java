package tiktoc.task.dao;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tiktoc.common.component.BaseMqProvider;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.video.VideoProcessResult;

import java.util.concurrent.CompletableFuture;

/**
 * 视频处理结果投递到消息队列
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class VideoProcessResultProvider extends BaseMqProvider<VideoProcessResult> {


    @Autowired
    public VideoProcessResultProvider(KafkaTemplate<String, Object> kafkaTemplate, ObjectMapper objectMapper) {
        super(kafkaTemplate, objectMapper);
    }

    @Override
    public String buildSelectKey(VideoProcessResult payload) {
        return payload.getVideoId();
    }

    @Override
    public CompletableFuture<org.springframework.kafka.support.SendResult<String, Object>> send(VideoProcessResult payload) {
        String topic = MqTopic.VIDEO_PROCESS_COMPLETE_TOPIC;
        return sendMsg(topic, payload);
    }

}
