package tiktoc.task.dao;


import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.dto.video.ChunkProcessTask;
import tiktoc.common.dto.video.VideoProcessTask;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.UploadTokenUtil;
import tiktoc.task.pipeline.PipelineOrchestrator;
import tiktoc.task.utils.ChunkStatusManager;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 视频处理任务入口，接受minio上传完成事件，触发流水线
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class VideoChunkProcessTaskConsumer {
    private final PipelineOrchestrator pipelineOrchestrator;
    private final ChunkStatusManager chunkStatusManager;
    private final ObjectMapper objectMapper;
    private final UploadTokenUtil jwtUtils;

    @Autowired
    public VideoChunkProcessTaskConsumer(PipelineOrchestrator pipelineOrchestrator,
                                         ChunkStatusManager chunkStatusManager,
                                         ObjectMapper objectMapper, UploadTokenUtil jwtUtils) {
        this.pipelineOrchestrator = pipelineOrchestrator;
        this.chunkStatusManager = chunkStatusManager;
        this.objectMapper = objectMapper;
        this.jwtUtils = jwtUtils;
    }

    @RetryableTopic(
            attempts = "4", // 最多尝试3次 (1次原始 + 3次重试)
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000), // 退避策略：1s, 2s, 4s (最大5s)
            include = {ApiException.class, NonTransientDataAccessException.class}, // 指定哪些异常触发重试
            // exclude = {DeserializationException.class}, // 指定哪些异常不触发重试，直接进DLT
            dltStrategy = DltStrategy.FAIL_ON_ERROR, // 当所有重试失败后，消息进入DLT且不抛异常给容器
            // dltTopicSuffix = ".DLT", // DLT topic 后缀
            // topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE, // 重试topic命名策略
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = MqTopic.CHUNK_PROCESS_TASK_TOPIC,
            groupId = "video-process-task-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void listenMinioEvents(ConsumerRecord<String, String> dataRecord, Acknowledgment acknowledgment) {

        String message = dataRecord.value();
        log.info("Received MinIO event: {}", message);

        ChunkProcessTask task = parseUploadUrl(message);
        if (task == null) {
            return;
        }
        try {
            chunkStatusManager.updateStatus(task.getVideoId(), task.getChunkId(), VideoProcessStage.CHUNK_UPLOADED);
        } catch (Exception e) {
            throw new ApiException(ResultCode.REPLICATE_REQUEST);
        }
        pipelineOrchestrator.startPipeline(task);
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.CHUNK_PROCESS_TASK_TOPIC + ".DLT", groupId = "video-process-task-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, String> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

    /**
     * 用户上传minio时携带额外的http头信息，minio将其打包转发到此处，解析获得文件元数据
     */
    private ChunkProcessTask parseUploadUrl(String message) {

        MinioEvent event;
        try {
            event = objectMapper.readValue(message, MinioEvent.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to process Kafka message: {}", message);
            throw new ApiException(ResultCode.FAILED_PARSE_JSON);
        }
        if (event.records == null || event.records.isEmpty()) {
            log.error("Empty Kafka message: {}", message);
            return null;
        }

        EventRecord record = event.records.getFirst();
        S3Object s3Object = record.s3.object;


        String objectName = s3Object.key;

        // 取所自定义头信息
        Map<String, String> metadata = s3Object.userMetadata;
        String uploadToken = metadata.get("upload-token");
        String chunkId = metadata.get("chunk-id");
        Optional<VideoProcessTask> videoTaskOpt = jwtUtils.parseToken(uploadToken);
        if (videoTaskOpt.isPresent()) {
            VideoProcessTask videoTask = videoTaskOpt.get();
            return new ChunkProcessTask(
                    videoTask.getVideoId(),
                    chunkId,
                    objectName,
                    videoTask.getWatermark(),
                    videoTask.getChunkNum()
            );
        }
        throw new ApiException(ResultCode.INVALID_TOKEN);
    }
}

// minio投递消息结构
class MinioEvent {
    @JsonProperty("Records")
    public List<EventRecord> records;
}

class EventRecord {
    public S3Info s3;
}

class S3Info {
    public S3Bucket bucket;
    public S3Object object;
}

class S3Bucket {
    public String name;
}

class S3Object {
    public String key; // 这就是 ObjectName
    public long size;
    @JsonProperty("userMetadata")
    public Map<String, String> userMetadata;
}