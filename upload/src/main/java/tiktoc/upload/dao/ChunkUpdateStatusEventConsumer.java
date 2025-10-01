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
import tiktoc.common.dto.video.ChunkStatusUpdate;
import tiktoc.upload.service.VmsUploadService;

/**
 * 更新视频分片处理状态
 *
 * @author huangqiang
 * @version 1.0
 */

@Slf4j
@Component
public class ChunkUpdateStatusEventConsumer {

    private final VmsUploadService vmsService;

    @Autowired
    public ChunkUpdateStatusEventConsumer(VmsUploadService vmsService) {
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
            topics = MqTopic.CHUNK_UPDATE_STATUS_TOPIC,
            groupId = "chunk-updates-status-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeEvent(ConsumerRecord<String, ChunkStatusUpdate> dataRecord, Acknowledgment acknowledgment) {
        ChunkStatusUpdate event = dataRecord.value();
        vmsService.updateChunkState(event);
        acknowledgment.acknowledge();
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.CHUNK_UPDATE_STATUS_TOPIC + ".DLT", groupId = "chunk-updates-status-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, ChunkStatusUpdate> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}