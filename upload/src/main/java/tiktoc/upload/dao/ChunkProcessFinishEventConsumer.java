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
import tiktoc.common.dto.video.ChunkProcessResult;
import tiktoc.upload.service.VmsUploadService;

/**
 * 消费视频分片结果
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class ChunkProcessFinishEventConsumer {

    private final VmsUploadService vmsService;

    @Autowired
    public ChunkProcessFinishEventConsumer(VmsUploadService vmsService) {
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
            topics = MqTopic.CHUNK_PROCESS_COMPLETE_TOPIC,
            groupId = "chunk-complete-process-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeEvent(ConsumerRecord<String, ChunkProcessResult> dataRecord, Acknowledgment acknowledgment) {
        ChunkProcessResult event = dataRecord.value();
        vmsService.completeChunkProcess(event);
        acknowledgment.acknowledge();

    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.CHUNK_PROCESS_COMPLETE_TOPIC + ".DLT", groupId = "chunk-complete-process-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, ChunkProcessResult> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}