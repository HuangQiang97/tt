package tiktoc.upload.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.service.RedisService;
import tiktoc.mbg.model.VmsVideoChunk;

import java.util.List;

/**
 * 分片处理状态管理器
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Component
public class ChunkStatusManager {

    private final RedisService redisService;

    @Autowired
    public ChunkStatusManager(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 初始化全部分片状态为CHUNK_UPLOADING
     */
    public void initStatus(Long videoId, List<VmsVideoChunk> metaList) {
        String objectKey = CacheKeyPrefix.VIDEO_STATUS_PREFIX + videoId;
        for (VmsVideoChunk meta : metaList) {
            redisService.hSet(objectKey, String.valueOf(meta.getId()), VideoProcessStage.CHUNK_UPLOADING.code);
        }
        log.info("Init all chunk status for video: {}, total chunks: {}", videoId, metaList.size());
    }
}