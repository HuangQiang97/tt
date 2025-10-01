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

/**
 * 直播消息展示限流器,基于标准令牌桶算法
 * 每个直播间对应一个独立的Redis Hash限流器
 */
@Slf4j
@Service
public class LiveMessageDisplayLimiter {

    private final RedisService redisService;
    private DefaultRedisScript<Long> redisScript;

    @Autowired
    public LiveMessageDisplayLimiter(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 加载用于直播限流的Lua脚本。
     */
    @PostConstruct
    public void init() {
        redisScript = new DefaultRedisScript<>();
        redisScript.setResultType(Long.class);
        redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/live_rate_limiter.lua")));
        log.info("Live message display limiter Lua script loaded successfully.");
    }

    /**
     * 尝试为指定直播间获取一个展示令牌。
     */
    public boolean acquire(String liveId, int ratePerSecond, int capacity) {

        String key = CacheKeyPrefix.LIVE_MESSAGE_RATE_LIMITER_PREFIX + liveId;
        List<String> keys = Collections.singletonList(key);
        Object[] args = new Object[]{
                ratePerSecond,
                capacity,
                System.currentTimeMillis(),
                1 // 默认获取一个令牌
        };

        try {
            Long result = redisService.executeScript(redisScript, keys, args);
            // Lua脚本返回1代表成功，0代表失败
            return Long.valueOf(1L).equals(result);
        } catch (Exception e) {
            log.error("Error executing live message limiter script for liveId: {}", liveId, e);
            // 默认拒绝请求
            return false;
        }
    }
}