package tiktoc.message.config;

import com.jd.platform.hotkey.client.ClientStarter;
import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.common.service.RedisService;
import tiktoc.common.util.BulletMessageUtil;
import tiktoc.mbg.mapper.MmsBulletMessageShowMapper;
import tiktoc.mbg.mapper.VmsVideoMapper;
import tiktoc.mbg.model.VmsVideo;
import tiktoc.mbg.model.VmsVideoExample;
import tiktoc.message.service.MessageDatabaseService;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 预热热门用户视频的弹幕消息
 *
 * @author huangqiang 2025/4/27 下午9:24
 * @version 1.0
 * @since 1.0
 */
@Configuration
@Getter
@Slf4j
public class HotkeyConfig {
    private final MessageDatabaseService databaseService;
    private final VmsVideoMapper vmsVideoMapper;
    private final MmsBulletMessageShowMapper messageShowMapper;
    private final RedisService redisService;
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
    public HotkeyConfig(MessageDatabaseService databaseService, VmsVideoMapper vmsVideoMapper, MmsBulletMessageShowMapper messageShowMapper, RedisService redisService) {
        this.databaseService = databaseService;
        this.vmsVideoMapper = vmsVideoMapper;
        this.messageShowMapper = messageShowMapper;
        this.redisService = redisService;
    }

    @PostConstruct
    public void init() {
        ClientStarter.Builder builder = new ClientStarter.Builder();
        ClientStarter starter = builder.setAppName("srv-message").setEtcdServer("http://127.0.0.1:2379").build();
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
                warmedCount = doWarmUp(memberId, warmedCount);
            }

            log.info("Cache warm-up completed. Warmed {} hot members", warmedCount);
        } catch (Exception e) {
            log.error("Cache warm-up failed", e);
        }
    }

    private int doWarmUp(Long memberId, int warmedCount) {
        try {
            VmsVideoExample videoExample = new VmsVideoExample();
            videoExample.createCriteria().andMemberIdEqualTo(memberId);
            List<VmsVideo> videos = vmsVideoMapper.selectByExample(videoExample);
            for (VmsVideo video : videos) {
                Map<Integer, List<BulletMessageVo>> messageMap = databaseService.initMessagesFromDatabase(video.getId());
                for (Map.Entry<Integer, List<BulletMessageVo>> entry : messageMap.entrySet()) {
                    Integer minute = entry.getKey();
                    List<BulletMessageVo> messages = entry.getValue();
                    String cacheKey = CacheKeyPrefix.HOT_VIDEO_PREFIX + BulletMessageUtil.buildCacheKey(video.getId(), minute);
                    redisService.set(cacheKey, messages);
                    JdHotKeyStore.forceSet(cacheKey, messages);
                }
                log.info("Warmed up cache for video {} ", video.getId());
            }
            warmedCount++;
        } catch (Exception e) {
            log.warn("Failed to warm up cache for member: {}", memberId, e);
        }
        return warmedCount;
    }
}