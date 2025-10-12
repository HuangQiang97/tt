package tiktoc.leaderboard.config;

import com.jd.platform.hotkey.client.ClientStarter;
import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.service.DatabaseService;

import java.util.List;

/**
 * 榜单本地缓存配置及预热榜单配置缓存
 *
 * @author huangqiang 2025/4/27 下午9:24
 * @version 1.0
 * @since 1.0
 */
@Configuration
@Getter
@Slf4j
public class HotkeyConfig {
    private final DatabaseService databaseService;

    @Value("${cache.caffeine.capacity}")
    int cap;


    @Autowired
    public HotkeyConfig(DatabaseService databaseService) {
        this.databaseService = databaseService;
    }

    @PostConstruct
    public void init() {
        ClientStarter.Builder builder = new ClientStarter.Builder();
        ClientStarter starter = builder.setAppName("srv-leaderboard").setEtcdServer("http://127.0.0.1:2379").setCaffeineSize(cap).build();
        starter.startPipeline();
    }

    /**
     * 应用启动后加载榜单配置并预热缓存
     */
    @PostConstruct
    public void warmUpCache() throws InterruptedException {
        Thread.sleep(5000);
        log.info("Starting cache warm-up process...");
        try {
            // 获取榜单配置并预热缓存
            String cacheKey = CacheKeyPrefix.LEADERBOARD_CONFIG_PREDIX;
            List<LeaderboardConfig> configs = databaseService.loadConfig();
            if (configs == null || configs.isEmpty()) {
                log.warn("No leaderboard configurations found to warm up.");
                configs = List.of();
            }
            JdHotKeyStore.forceSet(cacheKey, configs);
            log.info("Cache warm-up completed. Warmed {} hot members", configs.size());
        } catch (Exception e) {
            log.error("Cache warm-up failed", e);
        }
    }
}