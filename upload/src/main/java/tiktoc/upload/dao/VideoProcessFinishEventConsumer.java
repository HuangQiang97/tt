package tiktoc.upload.dao;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.video.VideoProcessResult;
import tiktoc.upload.service.VmsUploadService;

/**
 * 视频处理结果处理
 *
 * @author huangqiang
 * @version 1.0
 */


@Slf4j
@Component
public class VideoProcessFinishEventConsumer {

    private final VmsUploadService vmsService;

    @Autowired
    public VideoProcessFinishEventConsumer(VmsUploadService vmsService) {
        this.vmsService = vmsService;
    }

    // 通过 RetryableTopic 实现自动重试和死信队列
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.VIDEO_PROCESS_COMPLETE_TOPIC,
            groupId = "video-complete-process-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeEvent(ConsumerRecord<String, VideoProcessResult> dataRecord, Acknowledgment acknowledgment) {
        VideoProcessResult event = dataRecord.value();
        vmsService.completeVideoProcess(event);
        acknowledgment.acknowledge();
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.VIDEO_PROCESS_COMPLETE_TOPIC + ".DLT", groupId = "video-complete-process-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, VideoProcessResult> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}