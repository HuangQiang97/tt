package tiktoc.post.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jd.platform.hotkey.client.ClientStarter;
import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostCacheService;

import java.util.List;
import java.util.Set;

/**
 * 预热热门用户的本地缓存
 *
 * @author huangqiang 2025/4/27 下午9:24
 * @version 1.0
 * @since 1.0
 */
@Configuration
@Getter
@Slf4j
public class HotkeyConfig {
    private final PostCacheService cacheService;
    private final RedisService redisService;
    private final ObjectMapper objectMapper;
    @Value("${cache.caffeine.capacity}")
    int cap;
    @DubboReference(
            interfaceClass = FollowCacheService.class,
            version = "1.0.0",
            timeout = 5000,
            check = false,
            retries = 2,
            group = "default"
    )
    private FollowCacheService followCacheService;


    @Autowired
    public HotkeyConfig(PostCacheService cacheService, RedisService redisService, ObjectMapper objectMapper) {
        this.cacheService = cacheService;
        this.redisService = redisService;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        ClientStarter.Builder builder = new ClientStarter.Builder();
        ClientStarter starter = builder.setAppName("srv-post").setEtcdServer("http://127.0.0.1:2379").setCaffeineSize(cap).build();
        starter.startPipeline();
    }

    /**
     * 应用启动后预热缓存，热门用户发件箱和post计数加入本地缓存
     */
    @javax.annotation.PostConstruct
    public void warmUpCache() {
        log.info("Starting cache warm-up process...");
        try {
            // 获取热门用户列表并预热缓存
            Set<Long> hotMembers = followCacheService.hotMembers();
            int warmedCount = 0;

            for (Long memberId : hotMembers) {
                if (doWarmUp(memberId)) {
                    continue;
                }
                warmedCount++;
            }

            log.info("Cache warm-up completed. Warmed {} hot members", warmedCount);
        } catch (Exception e) {
            log.error("Cache warm-up failed", e);
        }
    }

    private boolean doWarmUp(Long memberId) {
        try {
            // 从Redis/DB中获取热门用户发件箱数据
            List<PostPublish> outbox = cacheService.outboxPostFromRedis(memberId);
            if (outbox == null || outbox.isEmpty()) {
                log.warn("No outbox posts found for member: {}", memberId);
                return true;
            }
            // 预热发件箱
            String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
            JdHotKeyStore.forceSet(outboxKey, outbox);
            // 预热post文本内容
            outbox.forEach(post -> {
                String postKey = CacheKeyPrefix.POST_CONTENT_PREFIX + post.getId();
                JdHotKeyStore.forceSet(postKey, post);
            });


        } catch (Exception e) {
            log.warn("Failed to warm up cache for member: {}", memberId, e);
        }
        return false;
    }
}