package tiktoc.task.utils;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.dto.video.ChunkStatusUpdate;
import tiktoc.common.service.RedisService;
import tiktoc.task.dao.VideoChunkUpdateStatusProvider;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 跟新分块处理状态
 *
 * @author huangqiang
 * @version 1.0
 */
@Component
public class ChunkStatusManager {
    private static final RedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);
    private final RedisService redisService;
    private final VideoChunkUpdateStatusProvider mqUpdateStatusProvider;
    private final MeterRegistry meterRegistry;
    @Value("${context.timeout.update-chunk-state-lock}")
    private int lockTimeoutSecond = 10;
    private final Duration lockTimeout = Duration.ofSeconds(lockTimeoutSecond);

    @Autowired
    public ChunkStatusManager(RedisService redisService, VideoChunkUpdateStatusProvider mqUpdateStatusProvider, MeterRegistry meterRegistry) {
        this.redisService = redisService;
        this.mqUpdateStatusProvider = mqUpdateStatusProvider;
        this.meterRegistry = meterRegistry;
    }

    /**
     * 更新分块处理状态
     */
    public void updateStatus(String videoId, String chunkId, VideoProcessStage nextStage) {
        int nextStatus = nextStage.code;
        // 分布式锁
        String lockKey = CacheKeyPrefix.CHUNK_LOCK_PREFIX + videoId + ":" + chunkId;
        String lockValue = Thread.currentThread() + UUID.randomUUID().toString();
        String objectKey = CacheKeyPrefix.VIDEO_STATUS_PREFIX + videoId;

        boolean updateResult = false;
        try {
            Boolean lockAcquired = redisService.setIfAbsent(lockKey, lockValue, lockTimeout);
            if (Boolean.TRUE.equals(lockAcquired)) {
                int currentStatus = (int) Objects
                        .requireNonNull(redisService.hGet(objectKey, chunkId));
                if (currentStatus + 1 == nextStatus) {
                    redisService.hSet(objectKey, chunkId, nextStatus);
                    updateResult = true;
                }
            }
        } finally {
            redisService.executeScript(RELEASE_LOCK_SCRIPT, Collections.singletonList(lockKey), lockValue);
        }
        // 更新數據庫中分片状态
        if (updateResult) {
            mqUpdateStatusProvider.send(new ChunkStatusUpdate(chunkId, nextStage));
            String videoProcessTimeKey = CacheKeyPrefix.VIDEO_PROCESS_TIME_PREFIX + videoId;
            // 开始视频处理计时
            if (nextStatus == VideoProcessStage.CHUNK_PROCESSING.code && Boolean.FALSE.equals(redisService.hasKey(videoProcessTimeKey))) {
                redisService.set(videoProcessTimeKey, System.currentTimeMillis() / 1000);
            }
        }
    }

    /**
     * 获得视频全部分片处理状态
     */
    private Map<Object, Object> getStatus(String videoId) {
        String objectKey = CacheKeyPrefix.VIDEO_STATUS_PREFIX + videoId;
        return redisService.hGetAll(objectKey);
    }

    /**
     * 检查全部分片是否处理完成
     */
    public boolean checkAllChunk(String videoId) {
        Map<Object, Object> status = getStatus(videoId);
        for (Map.Entry<Object, Object> chunkResultEntry : status.entrySet()) {
            if (!Integer.valueOf(String.valueOf(chunkResultEntry.getValue())).equals(VideoProcessStage.CHUNK_COMPLETED.code)) {
                return false;
            }
        }
        // 视频处理耗时
        String videoProcessTimeKey = CacheKeyPrefix.VIDEO_PROCESS_TIME_PREFIX + videoId;
        long startTime = Long.parseLong(String.valueOf(redisService.get(videoProcessTimeKey)));
        long endTime = System.currentTimeMillis() / 1000;
        Timer videoProcessTimer = meterRegistry.timer("pipeline_process_video_task_e2e_duration_seconds");
        videoProcessTimer.record(endTime - startTime, TimeUnit.SECONDS);
        return true;
    }
}