package tiktoc.leaderboard.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.leaderboard.service.UpdateEntityService;
import tiktoc.mbg.model.LmsLeaderboardData;

import javax.annotation.PostConstruct;
import java.time.Duration;
import java.util.*;

import static tiktoc.leaderboard.service.ConfigService.LOCK_TIMEOUT_SECONDS;
import static tiktoc.leaderboard.service.ConfigService.SEPARATOR;
import static tiktoc.leaderboard.service.impl.ConfigServiceImpl.SCORE_RANGES;

/**
 * 排行榜缓存服务
 */
@Slf4j
@Service
public class UpdateEntityServiceImpl implements UpdateEntityService {

    // 常量

    // Lua脚本：释放分布式锁，防止误删
    private static final RedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);
    private final DatabaseService databaseService;
    private final RedisService redisService;
    private DefaultRedisScript<Long> UPDATE_SCORE_SCRIPT;
    // redis实例数量
    @Value("${cache.instance}")
    private Integer INSTANCE_COUNT;

    @Autowired
    public UpdateEntityServiceImpl(DatabaseService databaseService, RedisService redisService) {
        this.databaseService = databaseService;
        this.redisService = redisService;
    }

    /**
     * 加载用于直播限流的Lua脚本。
     */
    @PostConstruct
    public void init() {
        UPDATE_SCORE_SCRIPT = new DefaultRedisScript<>();
        UPDATE_SCORE_SCRIPT.setResultType(Long.class);
        UPDATE_SCORE_SCRIPT.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/update_score.lua")));
        log.info("Update Leaderboard Lua script loaded successfully.");
    }

    @Override
    public void updateRank(String rankId, String sunKey, Map<Long, Integer> counterMap) {
        String leaderBoardKey = rankId + SEPARATOR + sunKey;
        try {
            log.info("开始更新排行榜数据: {}, 更新成员数: {}", leaderBoardKey, counterMap.size());

            // 数据回源检查
            if (!inCache(leaderBoardKey)) {
                log.info("榜单 {} 在缓存中不存在，尝试从数据库加载", leaderBoardKey);
                try {
                    // 尝试从数据库初始化榜单数据
                    initLeaderboard(leaderBoardKey);
                } catch (Exception e) {
                    log.warn("新榜单：{}", leaderBoardKey, e);
                }
            }

            // 按EntityID哈希分组到不同Redis实例
            Map<Integer, List<EntityUpdateRequest>> instanceGroups = groupEntitiesByHash(counterMap, leaderBoardKey);

            // 并行处理各个Redis实例的更新操作
            instanceGroups.entrySet().parallelStream().forEach(entry -> {
                int instanceIndex = entry.getKey();
                List<EntityUpdateRequest> requests = entry.getValue();
                processInstanceUpdates(leaderBoardKey, instanceIndex, requests);
            });

            log.info("排行榜更新完成: {}, 更新成员数: {}", leaderBoardKey, counterMap.size());
        } catch (Exception e) {
            log.error("更新排行榜数据失败: {}", leaderBoardKey, e);
            throw new ApiException(ResultCode.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 检查榜单是否存在于缓存中
     */
    private boolean inCache(String leaderBoardKey) {
        String keyBase = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey;

        // 检查所有Redis实例中是否存在榜单数据
        for (int i = 0; i < INSTANCE_COUNT; i++) {
            // 检查基于分数区间的ZSET是否存在
            for (ConfigService.ScoreRange range : SCORE_RANGES) {
                String key = keyBase + SEPARATOR + i + SEPARATOR + range.suffix();
                if (redisService.hasKey(key)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 初始化榜单数据
     */
    @Override
    public void initLeaderboard(String leaderBoardKey) {
        // 获取分布式锁
        String lockKey = CacheKeyPrefix.LEADERBOARD_INIT_LOCK_PREDIX + leaderBoardKey;
        String lockValue = Thread.currentThread().getName() + UUID.randomUUID();
        acquireDistributedLock(lockKey, lockValue);

        try {
            // 双重检查锁
            if (!inCache(leaderBoardKey)) {
                doInitLeaderboard(leaderBoardKey);
            }
        } finally {
            releaseDistributedLock(lockKey, lockValue);
        }
    }

    /**
     * 初始化榜单数据
     */
    private void doInitLeaderboard(String leaderBoardKey) {
        log.info("开始初始化榜单数据: {}", leaderBoardKey);

        // 解析leaderBoardKey获取rankId和subKey
        String[] parts = leaderBoardKey.split(SEPARATOR);
        if (parts.length < 2) {
            log.warn("无法从leaderBoardKey解析rankId和subKey: {}", leaderBoardKey);
            return;
        }

        String rankId = parts[0];
        String subKey = parts[1];
        // 从数据库加载数据，降序排列
        List<LmsLeaderboardData> leaderBoardRecord = databaseService.loadLeaderBoardData(rankId, subKey);

        if (leaderBoardRecord.isEmpty()) {
            log.warn("数据库中榜单数据为空: {}", leaderBoardKey);
            return;
        }

        // 按EntityID哈希分组到不同Redis实例
        Map<Integer, List<LmsLeaderboardData>> instanceGroups = new HashMap<>();
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderBoardKey;

        for (LmsLeaderboardData record : leaderBoardRecord) {
            Long entityId = record.getEntityId();
            int instanceIndex = calculateEntityHash(entityId) % INSTANCE_COUNT;
            instanceGroups.computeIfAbsent(instanceIndex, k -> new ArrayList<>()).add(record);
        }

        // 并行初始化各个Redis实例的数据
        instanceGroups.entrySet().parallelStream().forEach(entry -> {
            int instanceIndex = entry.getKey();
            List<LmsLeaderboardData> instanceData = entry.getValue();
            initInstance(leaderBoardKey, instanceIndex, instanceData, entityLocationKey);
        });

        log.info("榜单数据初始化完成: {}, 总记录数: {}", leaderBoardKey, leaderBoardRecord.size());
    }

    /**
     * 初始化单个Redis实例数据
     */
    private void initInstance(String leaderBoardKey, int instanceIndex,
                              List<LmsLeaderboardData> instanceData, String entityLocationKey) {

        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + SEPARATOR + instanceIndex + SEPARATOR;

        // 按分数区间分组数据
        Map<String, List<LmsLeaderboardData>> scoreRangeGroups = new HashMap<>();
        Map<Long, String> entityLocationMap = new HashMap<>();

        for (LmsLeaderboardData record : instanceData) {
            long score = record.getScore();
            ConfigService.ScoreRange targetRange = findScoreRange(score);

            scoreRangeGroups.computeIfAbsent(targetRange.suffix(), k -> new ArrayList<>()).add(record);
            entityLocationMap.put(record.getEntityId(), targetRange.suffix());
        }

        // 批量保存到Redis
        redisService.executePipelined(connection -> {
            // 保存各个分数区间的ZSET数据
            for (Map.Entry<String, List<LmsLeaderboardData>> rangeEntry : scoreRangeGroups.entrySet()) {
                String rangeSuffix = rangeEntry.getKey();
                List<LmsLeaderboardData> rangeData = rangeEntry.getValue();
                String zsetKey = instanceKeyPrefix + rangeSuffix;

                for (LmsLeaderboardData record : rangeData) {
                    connection.zSetCommands().zAdd(
                            zsetKey.getBytes(),
                            record.getScore(),
                            String.valueOf(record.getEntityId()).getBytes()
                    );
                }
            }

            // 保存实体到分数区间的映射
            for (Map.Entry<Long, String> locationEntry : entityLocationMap.entrySet()) {
                connection.hashCommands().hSet(
                        entityLocationKey.getBytes(),
                        String.valueOf(locationEntry.getKey()).getBytes(),
                        locationEntry.getValue().getBytes()
                );
            }

            return null;
        });

        log.debug("实例 {} 数据初始化完成，记录数: {}", instanceIndex, instanceData.size());
    }

    /**
     * 根据EntityID哈希将实体分组到不同Redis实例
     */
    private Map<Integer, List<EntityUpdateRequest>> groupEntitiesByHash(Map<Long, Integer> counterMap, String leaderBoardKey) {
        Map<Integer, List<EntityUpdateRequest>> instanceGroups = new HashMap<>();
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderBoardKey;

        for (Map.Entry<Long, Integer> entry : counterMap.entrySet()) {
            Long entityId = entry.getKey();
            Integer increment = entry.getValue();

            // 计算EntityID的哈希值，路由到固定Redis实例
            int instanceIndex = calculateEntityHash(entityId) % INSTANCE_COUNT;

            // 获取当前分数和所在ZSET
            EntityCurrentState currentState = getEntityCurrentState(leaderBoardKey, instanceIndex, entityId);

            // 计算新分数和目标ZSET
            int newScore = currentState.currentScore + increment;
            ConfigService.ScoreRange targetRange = findScoreRange(newScore);

            EntityUpdateRequest request = new EntityUpdateRequest(
                    entityId, increment, currentState, targetRange, entityLocationKey);

            instanceGroups.computeIfAbsent(instanceIndex, k -> new ArrayList<>()).add(request);
        }

        return instanceGroups;
    }

    /**
     * 计算EntityID的哈希值
     */
    private int calculateEntityHash(Long entityId) {
        // 使用简单但有效的哈希算法确保均匀分布
        return Math.abs(entityId.hashCode());
    }

    /**
     * 获取实体当前分数和所在ZSET
     */
    private EntityCurrentState getEntityCurrentState(String leaderBoardKey, int instanceIndex, Long entityId) {
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + SEPARATOR + instanceIndex + SEPARATOR;
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderBoardKey;

        // 尝试从位置映射中获取当前所在ZSET
        String currentZSetSuffix = (String) redisService.hGet(entityLocationKey, String.valueOf(entityId));

        if (currentZSetSuffix != null) {
            String currentZSetKey = instanceKeyPrefix + currentZSetSuffix;
            Double score = redisService.zSetScore(currentZSetKey, String.valueOf(entityId));
            if (score != null) {
                ConfigService.ScoreRange currentRange = findScoreRangeBySuffix(currentZSetSuffix);
                return new EntityCurrentState(score.intValue(), currentRange, currentZSetKey);
            }
        }

        // 新实体，默认分数为0
        ConfigService.ScoreRange defaultRange = SCORE_RANGES.getFirst(); // 0-1000
        return new EntityCurrentState(0, defaultRange, instanceKeyPrefix + defaultRange.suffix());
    }

    /**
     * 处理单个Redis实例的批量更新
     */
    private void processInstanceUpdates(String leaderBoardKey, int instanceIndex, List<EntityUpdateRequest> requests) {
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + SEPARATOR + instanceIndex + SEPARATOR;

        for (EntityUpdateRequest request : requests) {
            try {
                String currentZSetKey = request.currentState.currentZSetKey;
                String targetZSetKey = instanceKeyPrefix + request.targetRange.suffix();

                // 执行Lua脚本进行原子性更新
                Long result = redisService.executeScript(
                        UPDATE_SCORE_SCRIPT,
                        Collections.singletonList(String.valueOf(request.entityId)),
                        String.valueOf(request.increment),
                        currentZSetKey,
                        targetZSetKey,
                        request.entityLocationKey,
                        request.targetRange.suffix()
                );

                log.debug("实体 {} 更新结果: {}", request.entityId, result);

            } catch (Exception e) {
                log.error("更新实体 {} 失败", request.entityId, e);
            }
        }
    }

    /**
     * 根据分数查找对应的分数区间
     */
    private ConfigService.ScoreRange findScoreRange(double score) {
        for (ConfigService.ScoreRange range : SCORE_RANGES) {
            if (score >= range.minScore() && score <= range.maxScore()) {
                return range;
            }
        }
        // 默认返回最后一个区间（最大区间）
        return SCORE_RANGES.getLast();
    }

    /**
     * 根据后缀查找分数区间
     */
    private ConfigService.ScoreRange findScoreRangeBySuffix(String suffix) {
        for (ConfigService.ScoreRange range : SCORE_RANGES) {
            if (range.suffix().equals(suffix)) {
                return range;
            }
        }
        return SCORE_RANGES.getFirst(); // 默认返回第一个区间
    }


    /**
     * 获取分布式锁
     */
    private void acquireDistributedLock(String lockKey, String lockValue) {
        while (!redisService.setIfAbsent(lockKey, lockValue, Duration.ofSeconds(LOCK_TIMEOUT_SECONDS))) {
            log.debug("获取锁失败，等待重试，lockKey: {}", lockKey);
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiException(ResultCode.THREAD_INTERRUPTED);
            }
        }
    }

    /**
     * 释放分布式锁
     */
    private void releaseDistributedLock(String lockKey, String lockValue) {
        try {
            redisService.executeScript(RELEASE_LOCK_SCRIPT, Collections.singletonList(lockKey), lockValue);
        } catch (Exception e) {
            log.warn("释放锁失败: {}", lockKey, e);
        }
    }


    /**
     * 实体当前状态
     */
    private record EntityCurrentState(int currentScore, ConfigService.ScoreRange currentRange,
                                      String currentZSetKey) {
    }

    /**
     * 实体更新请求
     */
    private record EntityUpdateRequest(
            Long entityId,
            Integer increment,
            EntityCurrentState currentState,
            ConfigService.ScoreRange targetRange,
            String entityLocationKey
    ) {
    }


}
