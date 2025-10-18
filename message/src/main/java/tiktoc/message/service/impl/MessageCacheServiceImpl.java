package tiktoc.message.service.impl;

import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.common.service.RedisService;
import tiktoc.common.util.BulletMessageUtil;
import tiktoc.message.service.MessageCacheService;
import tiktoc.message.service.MessageDatabaseService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 从缓存获取消息服务
 */
@Slf4j
@Service
public class MessageCacheServiceImpl implements MessageCacheService {

    private final RedisService redisService;
    private final MessageDatabaseService messageDatabaseService;

    @Value("${cache.empty_message_expire}")
    private int emptyCacheExpireSeconds;

    @Autowired
    public MessageCacheServiceImpl(RedisService redisService,
                                   MessageDatabaseService messageDatabaseService) {
        this.redisService = redisService;
        this.messageDatabaseService = messageDatabaseService;
    }

    @Override
    public List<BulletMessageVo> getMessageAt(Long videoId, Integer minute) {

        String cacheKey = CacheKeyPrefix.HOT_VIDEO_PREFIX + BulletMessageUtil.buildCacheKey(videoId, minute);

        // 本地缓存
        Object localMessages = JdHotKeyStore.getValue(cacheKey);
        if (localMessages != null) {
            return objectToMessages(localMessages);
        }

        // Redis 缓存
        List<BulletMessageVo> redisMessages = loadMessagesFromRedis(cacheKey);
        if (redisMessages != null) {
            // 将Redis数据更新到本地缓存
            try {
                JdHotKeyStore.smartSet(cacheKey, redisMessages);
            } catch (Exception e) {
                log.warn("Failed to update local cache for key {}: {}", cacheKey, e.getMessage());
            }
            return redisMessages;
        }

        // 从数据库加载
        log.info("Cache miss for video {} at minute {}, loading from database", videoId, minute);
        return loadMessagesFromDatabase(videoId, minute);
    }

    @SuppressWarnings("unchecked")
    private List<BulletMessageVo> objectToMessages(Object obj) {
        if (obj == null) {
            return Collections.emptyList();
        }

        try {
            if (obj instanceof List<?> messagesObject) {
                // 检查是否为空列表
                if (messagesObject.isEmpty()) {
                    return Collections.emptyList();
                }
                List<BulletMessageVo> messageVos = new ArrayList<>(messagesObject.size());
                for (Object message : messagesObject) {
                    if (message instanceof BulletMessageVo vo) {
                        messageVos.add(vo);
                    } else {
                        log.warn("Invalid message type in cache: {}", message != null ? message.getClass() : "null");
                    }
                }
                return messageVos;
            }
        } catch (Exception e) {
            log.error("Error converting cached object to messages: {}", e.getMessage(), e);
        }

        return Collections.emptyList();
    }

    /**
     * Redis 缓存加载数据
     */
    private List<BulletMessageVo> loadMessagesFromRedis(String cacheKey) {
        try {
            Object cachedData = redisService.get(cacheKey);
            if (cachedData == null) {
                return Collections.emptyList();
            }
            // 如果Redis中是空列表，也应该返回空列表而不是null，避免重复查询数��库
            return objectToMessages(cachedData);
        } catch (Exception e) {
            log.error("Failed to load messages from Redis for key {}: {}", cacheKey, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 从数据库加载消息并更新缓存
     */
    private List<BulletMessageVo> loadMessagesFromDatabase(Long videoId, Integer minute) {
        try {
            List<BulletMessageVo> messages = messageDatabaseService.initMessagesFromDatabase(videoId, minute);
            updateCache(videoId, minute, messages);
            log.info("Successfully loaded {} messages for video {} at minute {} from database",
                    messages.size(), videoId, minute);
            return messages;
        } catch (Exception e) {
            log.error("Failed to load messages from database for video {} at minute {}: {}",
                    videoId, minute, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 更新本地缓存和 Redis 缓存
     */
    private void updateCache(Long videoId, Integer minute, List<BulletMessageVo> messages) {
        String cacheKey = CacheKeyPrefix.HOT_VIDEO_PREFIX + BulletMessageUtil.buildCacheKey(videoId, minute);

        // 更新本地缓存
        try {
            JdHotKeyStore.smartSet(cacheKey, messages);
        } catch (Exception e) {
            log.warn("Failed to update local cache for key {}: {}", cacheKey, e.getMessage());
        }

        // 更新Redis缓存
        try {
            if (messages.isEmpty()) {
                // 空消息列表设置较短的过期时间，防止缓存穿透
                redisService.setIfAbsent(cacheKey, messages, Duration.ofSeconds(emptyCacheExpireSeconds));
            } else {
                redisService.set(cacheKey, messages);
            }
        } catch (Exception e) {
            log.error("Failed to update Redis cache for key {}: {}", cacheKey, e.getMessage(), e);
        }
    }

}
