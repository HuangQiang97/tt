package tiktoc.follow.config;

import com.jd.platform.hotkey.client.ClientStarter;
import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * HotkeyConfig
 *
 * @author huangqiang 2025/4/27 下午9:24
 * @version 1.0
 * @since 1.0
 */
@Configuration
@Getter
@Slf4j
public class HotkeyConfig {
    private final FollowCacheService followCacheService;
    @Value("${cache.caffeine.maximum-size}")
    int cap;

    @Autowired
    public HotkeyConfig(FollowCacheService followCacheService) {
        this.followCacheService = followCacheService;
    }

    @PostConstruct
    public void init() {
        ClientStarter.Builder builder = new ClientStarter.Builder();
        ClientStarter starter = builder.setAppName("srv-follow").setEtcdServer("http://127.0.0.1:2379").setCaffeineSize(cap).build();
        // 缓存规则

        starter.startPipeline();
    }

    /**
     * 应用启动后预热缓存
     */
    @javax.annotation.PostConstruct
    public void warmUpCache() throws InterruptedException {
        Thread.sleep(5000);
        log.info("Starting cache warm-up process...");
        try {
            // 获取热门用户列表并预热缓存
            Set<Long> hotMembers = followCacheService.hotMembers();
            if (hotMembers == null) {
                log.warn("No hot members found for cache warm-up");
                hotMembers = Set.of();
            }
            JdHotKeyStore.forceSet(CacheKeyPrefix.HOT_MEMBER_PREFIX, hotMembers);
            int warmedCount = 0;

            for (Long memberId : hotMembers) {
                warmedCount = doWarmUp(memberId, warmedCount);
            }

            log.info("Cache warm-up completed. Warmed {} hot members", warmedCount);
        } catch (Exception e) {
            log.error("Cache warm-up failed", e);
        }
    }

    private int doWarmUp(Long memberId, int warmedCount) {
        try {
            // 预热关注列表
            List<Long> followingMembers = new ArrayList<>(followCacheService.followingSet(memberId));
            String followingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + memberId;
            JdHotKeyStore.forceSet(followingKey, followingMembers);

            // 预热粉丝列表
            List<Long> followerMembers = new ArrayList<>(followCacheService.followedSet(memberId));
            String followerKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;
            JdHotKeyStore.forceSet(followerKey, followerMembers);

            // 关注数
            int followingCount = followCacheService.followingCount(memberId);
            JdHotKeyStore.forceSet(CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + memberId, followingCount);

            // 被关注数
            int followerCount = followCacheService.followedCount(memberId);
            JdHotKeyStore.forceSet(CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + memberId, followerCount);

            warmedCount++;
        } catch (Exception e) {
            log.warn("Failed to warm up cache for member: {}", memberId, e);
        }
        return warmedCount;
    }
}