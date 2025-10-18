package tiktoc.leaderboard.component;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.DatabaseService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static tiktoc.leaderboard.service.ConfigService.SCORE_RANGES;
import static tiktoc.leaderboard.service.ConfigService.SEPARATOR;

// @Value("${cache-policy}") equals "through" 时加载EntityPersistenceTask组件
@ConditionalOnProperty(name = "cache-policy", havingValue = "through")
@Component
@Slf4j
public class EntityPersistenceTask {

    private final RedisService redisService;
    private final DatabaseService databaseService;
    @Value("${cache.instance}")
    private Integer instanceCount;
    @Value("${cache.scan-count}")
    private Integer scanCount;

    @Autowired
    public EntityPersistenceTask(RedisService redisService, DatabaseService databaseService) {
        this.redisService = redisService;
        this.databaseService = databaseService;
    }

    @Scheduled(cron = "0 */1 * * * ?")
    public void persist() {
        // 获取所有榜单Key
        Set<LeaderboardInstance> leaderboardKeys = getLeaderboardKeys();
        // 并行处理每个榜单的持久化
        leaderboardKeys.parallelStream().forEach(this::doPersist);
    }


    /**
     * 持久化单个榜单数据
     */
    private void doPersist(LeaderboardInstance leaderboardKey) {
        try {
            log.debug("开始持久化榜单: {}", leaderboardKey);

            // 从所有分片检索用户
            List<CompletableFuture<List<ZSetMember>>> futures = new ArrayList<>();

            for (int instanceIndex = 0; instanceIndex < instanceCount; instanceIndex++) {
                final int index = instanceIndex;
                CompletableFuture<List<ZSetMember>> future = CompletableFuture.supplyAsync(() ->
                        getInstanceMembers(leaderboardKey, index));
                futures.add(future);
            }

            // 等待所有分片的数据返回
            List<ZSetMember> allMembers = futures.stream()
                    .map(CompletableFuture::join)
                    .flatMap(List::stream)
                    .toList();

            // 将列表写入物化视图缓存
            writeToDatabase(leaderboardKey, allMembers);

            log.debug("榜单持久化完成: {}, 成员数量: {}", leaderboardKey, allMembers.size());

        } catch (Exception e) {
            log.error("聚合榜单TopN失败: {}", leaderboardKey, e);
        }
    }

    private void writeToDatabase(LeaderboardInstance leaderboardKey, List<ZSetMember> allMembers) {
        if (allMembers.isEmpty()) {
            log.debug("没有成员需要持久化: {}", leaderboardKey);
            return;
        }

        try {
            // 持久化到数据库
            databaseService.batchUpdateOrInsert(leaderboardKey.rankId, leaderboardKey.subRankKey, allMembers);
            log.debug("持久化到数据库完成: {}, 成员数量: {}", leaderboardKey, allMembers.size());
        } catch (Exception e) {
            log.error("持久化榜单数据失败: {}, 成员数量: {}", leaderboardKey, allMembers.size(), e);
        }
    }

    /**
     * 从单个实例获取TopN成员
     */
    private List<ZSetMember> getInstanceMembers(LeaderboardInstance leaderboardKey, int instanceIndex) {
        List<ZSetMember> instanceMembers = new ArrayList<>();
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey.leaderBoardKey() + SEPARATOR + instanceIndex + SEPARATOR;

        try {
            // 从每个分数区间收集数据
            for (int i = SCORE_RANGES.size() - 1; i >= 0; i -= 1) {
                ConfigService.ScoreRange range = SCORE_RANGES.get(i);
                String zsetKey = instanceKeyPrefix + range.suffix();
                if (Boolean.TRUE.equals(redisService.hasKey(zsetKey))) {
                    // 获取该ZSET的TopN成员
                    List<ZSetMember> members = redisService.zSetReverseRangeWithScores(zsetKey, 0L, Long.MAX_VALUE);
                    instanceMembers.addAll(members);
                }
            }

            return instanceMembers;

        } catch (Exception e) {
            log.error("获取实例成员失败: leaderboard={}, instance={}", leaderboardKey, instanceIndex, e);
            return new ArrayList<>();
        }
    }

    private Set<LeaderboardInstance> getLeaderboardKeys() {
        try {
            // 通过扫描Redis中的榜单数据Key来获取活跃榜单
            Set<LeaderboardInstance> leaderboardKeys = new HashSet<>();
            String pattern = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + "*";
            Set<String> keys = redisService.scanKey(pattern, scanCount);

            for (String key : keys) {
                // 从key中提取榜单标识
                // LEADERBOARD_DATA_PREDIX + leaderboardKey + ":" + instanceIndex + ":" + rangeSuffix
                String[] parts = key.replace(CacheKeyPrefix.LEADERBOARD_DATA_PREDIX, "").split(SEPARATOR);
                if (parts.length >= 3) {
                    String subKey = parts[1] + SEPARATOR + parts[2] + SEPARATOR + parts[3];
                    leaderboardKeys.add(new LeaderboardInstance(parts[0], subKey, parts[0] + SEPARATOR + subKey));
                }
            }

            return leaderboardKeys;

        } catch (Exception e) {
            log.error("获取活跃榜单Key失败", e);
            return new HashSet<>();
        }
    }

    private record LeaderboardInstance(String rankId, String subRankKey, String leaderBoardKey) {
    }
}