package tiktoc.message.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.service.RedisService;

import javax.annotation.PostConstruct;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 视频弹幕展示限流器
 * Hash结构内实现的、分钟级别的令牌桶算法
 */
@Slf4j
@Service
public class VideoMessageDisplayLimiter {

    private final RedisService redisService;
    private DefaultRedisScript<Long> redisScript;

    @Autowired
    public VideoMessageDisplayLimiter(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 加载Lua脚本。
     */
    @PostConstruct
    public void init() {
        redisScript = new DefaultRedisScript<>();
        redisScript.setResultType(Long.class);
        redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/video_rate_limiter.lua")));
        log.info("video message display limiter Lua script loaded successfully.");
    }

    /**
     * 尝试获取一个令牌
     */
    public boolean acquire(String videoId, long videoTimestampSeconds, int ratePerSecond, int capacity) {
        String key = CacheKeyPrefix.VIDEO_MESSAGE_RATE_LIMITER_PREFIX + videoId;
        long minuteIndex = TimeUnit.SECONDS.toMinutes(videoTimestampSeconds);

        List<String> keys = Collections.singletonList(key);
        Object[] args = new Object[]{
                minuteIndex,
                ratePerSecond,
                capacity,
                System.currentTimeMillis(),
                1// 默认获取一个令牌
        };

        try {
            Long result = redisService.executeScript(redisScript, keys, args);
            // 1代表成功，0代表失败
            return Long.valueOf(1L).equals(result);
        } catch (Exception e) {
            log.error("Error executing danmaku limiter script for videoId: {}", videoId, e);
            // 默认拒绝请求
            return false;
        }
    }
}