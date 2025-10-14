package tiktoc.leaderboard.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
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

    // Lua脚本：释放分布式锁，防止误删
    private static final RedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);
    private final DatabaseService databaseService;
    private final RedisService redisService;
    private final RedisTemplate<String, Object> redisTemplate;
    private DefaultRedisScript<Long> UPDATE_SCORE_SCRIPT;
    // redis实例数量
    @Value("${cache.instance}")
    private Integer INSTANCE_COUNT;

    @Value("${cache-policy}")
    private String CACHE_POLICY;

    @Autowired
    public UpdateEntityServiceImpl(DatabaseService databaseService, RedisService redisService, RedisTemplate<String, Object> redisTemplate) {
        this.databaseService = databaseService;
        this.redisService = redisService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 加载用于更新榜单成员的Lua脚本。
     */
    @PostConstruct
    public void init() {
        UPDATE_SCORE_SCRIPT = new DefaultRedisScript<>();
        UPDATE_SCORE_SCRIPT.setResultType(Long.class);
        UPDATE_SCORE_SCRIPT.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/update_score.lua")));
        log.info("Update Leaderboard Lua script loaded successfully.");
    }

    @Override
    public void updateRank(String rankId, String subKey, List<LmsLeaderboardData> updates) {
        // 绝对分数覆盖
        Map<Long, Double> targetScores = new HashMap<>();
        for (LmsLeaderboardData d : updates) {
            targetScores.put(d.getEntityId(), d.getScore());
        }
        updateRankInternal(rankId, subKey, targetScores.keySet(),
                (leaderBoardKey, entityId, oldRange, instanceIndex) ->
                        targetScores.get(entityId) == null ? 0D : targetScores.get(entityId));
    }

    @Override
    public void updateRank(String rankId, String subKey, Map<Long, Double> deltas) {
        // 增量更新
        updateRankInternal(rankId, subKey, deltas.keySet(),
                (leaderBoardKey, entityId, oldRange, instanceIndex) -> {
                    String oldZSetKey = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + SEPARATOR + instanceIndex + SEPARATOR + oldRange.suffix();
                    Double oldScore = redisService.zSetScore(oldZSetKey, entityId.intValue());
                    int base = oldScore == null ? 0 : oldScore.intValue();
                    Double delta = deltas.get(entityId);
                    return base + (delta == null ? 0D : delta);
                });
    }

    /**
     * 公共更新逻辑
     */
    private void updateRankInternal(String rankId, String subKey,
                                    Collection<Long> entityIds,
                                    ScoreCalculator calculator) {
        String leaderBoardKey = rankId + SEPARATOR + subKey;
        try {
            log.info("开始更新排行榜数据: {}, 更新成员数: {}", leaderBoardKey, entityIds.size());
            // 只在cache aside策略下触发从数据库加载数据
            // through策略通过redis aof+rdb初始化数据，数据库只作为持久化存储
            if ("aside".equals(CACHE_POLICY)) {
                if (!inCache(leaderBoardKey)) {
                    log.info("榜单 {} 在缓存中不存在，尝试从数据库加载", leaderBoardKey);
                    try {
                        initLeaderboard(rankId, subKey, leaderBoardKey);
                    } catch (Exception e) {
                        log.warn("新榜单：{}", leaderBoardKey, e);
                    }
                }
            }

            // 分组
            Map<Integer, List<EntityUpdateRequest>> instanceGroups =
                    groupEntities(leaderBoardKey, entityIds, calculator);

            // 并行处理
            instanceGroups.entrySet().parallelStream().forEach(entry ->
                    processInstanceUpdates(leaderBoardKey, entry.getKey(), entry.getValue()));

            log.info("排行榜更新完成: {}, 更新成员数: {}", leaderBoardKey, entityIds.size());
        } catch (Exception e) {
            log.error("更新排行榜数据失败: {}", leaderBoardKey, e);
            throw new ApiException(ResultCode.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 通用分组
     */
    private Map<Integer, List<EntityUpdateRequest>> groupEntities(
            String leaderBoardKey,
            Collection<Long> entityIds,
            ScoreCalculator calculator) {

        Map<Integer, List<EntityUpdateRequest>> instanceGroups = new HashMap<>();
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderBoardKey;

        for (Long entityId : entityIds) {
            int instanceIndex = calculateEntityHash(entityId) % INSTANCE_COUNT;
            ConfigService.ScoreRange oldRange = getEntityOldRange(leaderBoardKey, entityId);
            double newScore = calculator.calculate(leaderBoardKey, entityId, oldRange, instanceIndex);
            ConfigService.ScoreRange newRange = findScoreRangeByScore(newScore);

            EntityUpdateRequest request = new EntityUpdateRequest(
                    entityId, newScore, oldRange, newRange, entityLocationKey);

            instanceGroups.computeIfAbsent(instanceIndex, k -> new ArrayList<>()).add(request);
        }
        return instanceGroups;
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
    public void initLeaderboard(String rankId, String subKey, String leaderBoardKey) {
        // 获取分布式锁
        String lockKey = CacheKeyPrefix.LEADERBOARD_INIT_LOCK_PREDIX + leaderBoardKey;
        String lockValue = Thread.currentThread().getName() + UUID.randomUUID();
        acquireDistributedLock(lockKey, lockValue);

        try {
            // 双重检查锁
            if (!inCache(leaderBoardKey)) {
                doInitLeaderboard(rankId, subKey, leaderBoardKey);
            }
        } finally {
            releaseDistributedLock(lockKey, lockValue);
        }
    }

    /**
     * 初始化榜单数据
     */
    private void doInitLeaderboard(String rankId, String subKey, String leaderBoardKey) {
        log.info("开始初始化榜单数据: {}", leaderBoardKey);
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
            Double score = record.getScore();
            ConfigService.ScoreRange targetRange = findScoreRangeByScore(score);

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
                        ("\"" + locationEntry.getValue() + "\"").getBytes()
                );
            }

            return null;
        });

        log.debug("实例 {} 数据初始化完成，记录数: {}", instanceIndex, instanceData.size());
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
    private ConfigService.ScoreRange getEntityOldRange(String leaderBoardKey, Long entityId) {
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderBoardKey;
        // 从位置映射中获取当前所在ZSET
        String oldZSetSuffix = (String) redisService.hGet(entityLocationKey, String.valueOf(entityId));

        if (oldZSetSuffix != null) {
            return findScoreRangeBySuffix(oldZSetSuffix);
        }

        // 新实体，默认分数为0
        return SCORE_RANGES.getFirst(); // 0-1000
    }

    /**
     * 处理单个Redis实例的批量更新
     */
    private void processInstanceUpdates(String leaderBoardKey, int instanceIndex, List<EntityUpdateRequest> requests) {
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + SEPARATOR + instanceIndex + SEPARATOR;

        for (EntityUpdateRequest request : requests) {
            try {
                String oldZSetKey = instanceKeyPrefix + request.oldRange.suffix();
                String newZSetKey = instanceKeyPrefix + request.newRange.suffix();

                // 执行Lua脚本进行原子性更新
                List<String> keys = Collections.singletonList(String.valueOf(request.entityId));
                Object[] args = {
                        String.valueOf(request.newScore),
                        oldZSetKey,
                        newZSetKey,
                        request.entityLocationKey,
                        // 包装成JSON字符串
                        "\"" + request.newRange.suffix() + "\""
                };

                // 避免默认的JSON序列化器
                @SuppressWarnings("unchecked")
                Long result = redisTemplate.execute(
                        UPDATE_SCORE_SCRIPT,
                        StringRedisSerializer.UTF_8, // argsSerializer: 强制使用字符串序列化器处理参数
                        (RedisSerializer<Long>) redisTemplate.getValueSerializer(),
                        keys,
                        args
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
    private ConfigService.ScoreRange findScoreRangeByScore(double score) {
        for (ConfigService.ScoreRange range : SCORE_RANGES) {
            if (score >= range.minScore() && score < range.maxScore()) {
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
     * 分数计算策略
     */
    @FunctionalInterface
    private interface ScoreCalculator {
        /**
         * @param leaderBoardKey 榜单key
         * @param entityId       实体ID
         * @param oldRange       旧区间
         * @param instanceIndex  实例索引
         * @return 新分数
         */
        double calculate(String leaderBoardKey, Long entityId,
                         ConfigService.ScoreRange oldRange, int instanceIndex);
    }


    /**
     * 实体更新请求
     */
    private record EntityUpdateRequest(
            Long entityId,
            Double newScore,
            ConfigService.ScoreRange oldRange,
            ConfigService.ScoreRange newRange,
            String entityLocationKey
    ) {
    }

}
