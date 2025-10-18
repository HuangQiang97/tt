package tiktoc.leaderboard.service.impl;

import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.leaderboard.LeaderboardMemberVo;
import tiktoc.common.dto.member.MemberVo;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.leaderboard.service.RankShowService;
import tiktoc.mbg.model.UmsMember;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static tiktoc.leaderboard.service.ConfigService.SCORE_RANGES;

@Slf4j
@Service
public class RankShowServiceImpl implements RankShowService {
    private final DatabaseService databaseService;
    private final RedisService redisService;
    private final ExecutorService executorService;

    // 实例数量
    @Value("${cache.instance}")
    private Integer instanceCount;
    // 上下文用户数量
    @Value("${cache.show-context-size}")
    private int contextSize;

    @Value("${cache.score-buffer-ratio}")
    private double scoreBufferRatio;

    @Autowired
    public RankShowServiceImpl(DatabaseService databaseService, RedisService redisService) {
        this.databaseService = databaseService;
        this.redisService = redisService;
        this.executorService = Executors.newFixedThreadPool(10);
    }

    @Override
    public List<LeaderboardMemberVo> topLeader(String rankId, String subKey) {
        // 先查本地缓存（HotKey 本地内存）
        String leaderBoardKey = rankId + ":" + subKey;
        String key = CacheKeyPrefix.LEADERBOARD_TOP_CACHE_PREDIX + leaderBoardKey;

        Object cacheVal = JdHotKeyStore.getValue(key);
        if (cacheVal instanceof List<?> cached && !cached.isEmpty()) {
            return cached.stream()
                    .filter(LeaderboardMemberVo.class::isInstance)
                    .map(LeaderboardMemberVo.class::cast)
                    .toList();
        }

        Object leaderObject = redisService.get(key);
        if (leaderObject instanceof List<?> leaderList && !leaderList.isEmpty()) {
            List<LeaderboardMemberVo> leaders = leaderList.stream()
                    .filter(LeaderboardMemberVo.class::isInstance)
                    .map(LeaderboardMemberVo.class::cast)
                    .toList();
            JdHotKeyStore.forceSet(key, leaders);
            return leaders;
        }

        return Collections.emptyList();
    }

    // 查询成员排名，成员前后各CONTEXT_SIZE名用户
    @Override
    public List<LeaderboardMemberVo> selfRank(Long memberId, String rankId, String subKey) {
        try {
            String leaderboardKey = rankId + ":" + subKey;

            // 获取用户分数信息和所在分数区间
            EntityScoreInfo entityInfo = getEntityInfo(memberId, leaderboardKey);
            if (entityInfo == null) {
                return Collections.emptyList(); // 用户不在榜单中
            }

            // 计算用户准确的全局排名
            int globalRank = calculateGlobalRank(entityInfo, leaderboardKey);
            if (globalRank <= 0) {
                return Collections.emptyList();
            }

            // 确定需要查询的分数范围
            ScoreQueryRange queryRange = calculateQueryRange(entityInfo);

            // 并发查询所有实例中分数范围内的用户
            List<RankedMember> candidateMembers = queryMemberInRange(leaderboardKey, queryRange);

            // 检查是否需要跨桶查询补齐邻居
            List<RankedMember> finalMembers = completeNeighbors(candidateMembers, entityInfo, leaderboardKey);

            // 应用层聚合、排序、筛选最终结果
            return buildNeighbors(finalMembers, memberId, globalRank, contextSize);

        } catch (Exception e) {
            log.error("查询用户排名失败: memberId={}, rankId={}, subKey={}",
                    memberId, rankId, subKey, e);
            return Collections.emptyList();
        }
    }

    /**
     * 构建最终结果
     */
    private List<LeaderboardMemberVo> buildNeighbors(List<RankedMember> members, Long targetEntityId,
                                                     int entityGlobalRank, int contextSize) {
        // 按分数降序排序
        members.sort((a, b) -> Double.compare(b.score, a.score));

        // 找到目标用户位置
        int entityIndex = -1;
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).entityId.equals(targetEntityId)) {
                entityIndex = i;
                break;
            }
        }

        if (entityIndex == -1) {
            return List.of();
        }

        // 确定返回范围
        int start = Math.max(0, entityIndex - contextSize);
        int end = Math.min(members.size(), entityIndex + contextSize + 1);

        List<LeaderboardMemberVo> result = new ArrayList<>();
        for (int i = start; i < end; i++) {
            RankedMember member = members.get(i);
            // 计算该成员的准确全局排名
            int memberGlobalRank = entityGlobalRank + (i - entityIndex);

            LeaderboardMemberVo memberVo = createMemberVo(member, memberGlobalRank);
            result.add(memberVo);
        }

        return result;
    }

    @Override
    public String selfAppropriateRank(Long memberId, String rankId, String subKey) {
        try {
            String leaderboardKey = rankId + ":" + subKey;

            // 分数和所在分数区间
            EntityScoreInfo entityScoreInfo = getEntityInfo(memberId, leaderboardKey);
            if (entityScoreInfo == null) {
                return "未上榜";
            }

            // 分数区间统计数据
            Map<String, Long> quantileMap = getQuantileData(leaderboardKey);
            Long totalMembers = getEntityCount(leaderboardKey);

            if (quantileMap == null || totalMembers == null || totalMembers <= 0) {
                return "数据异常";
            }

            // 计算所在分数段之上的所有用户总数
            long countHigher = calculateCountHigher(entityScoreInfo.scoreRange.suffix(), quantileMap);

            // 计算在全局分数桶内的排名偏移量
            long estimatedRankOffset = estimatedRankOffset(entityScoreInfo, quantileMap);

            // 估算排名
            double estimatedRank = (double) countHigher + estimatedRankOffset;

            // 计算百分比，量化到5%精度

            int percentage = (int) (Math.round(estimatedRank / totalMembers * 20) * 5);
            return String.format("%d%%", Math.clamp(percentage, 0, 100));

        } catch (Exception e) {
            log.error("计算用户排名百分比失败: memberId={}, rankId={}, subKey={}",
                    memberId, rankId, subKey, e);
            return "计算失败";
        }
    }

    /**
     * 获取分数区间统计数据
     */
    @SuppressWarnings("unchecked")
    private Map<String, Long> getQuantileData(String leaderboardKey) {
        String quantileCacheKey = CacheKeyPrefix.LEADERBOARD_QUANTILE_CACHE_PREDIX + leaderboardKey;

        // 先从本地缓存获取
        Object localCache = JdHotKeyStore.getValue(quantileCacheKey);
        if (localCache instanceof Map) {
            try {
                return (Map<String, Long>) localCache;
            } catch (ClassCastException e) {
                log.warn("本地缓存类型转换失败: {}", quantileCacheKey);
            }
        }

        // 从Redis获取
        Object redisCache = redisService.get(quantileCacheKey);
        if (redisCache instanceof Map) {
            try {
                Map<String, Long> result = (Map<String, Long>) redisCache;
                JdHotKeyStore.forceSet(quantileCacheKey, result);
                return result;
            } catch (ClassCastException e) {
                log.warn("Redis缓存类型转换失败: {}", quantileCacheKey);
            }
        }

        return Collections.emptyMap();
    }

    /**
     * 获取榜单总用户数
     */
    private Long getEntityCount(String leaderboardKey) {
        String totalCacheKey = CacheKeyPrefix.LEADERBOARD_TOTAL_CACHE_PREDIX + leaderboardKey;

        // 先从本地缓存获取
        Object localCache = JdHotKeyStore.getValue(totalCacheKey);
        if (localCache instanceof Number count) {
            return count.longValue();
        }

        // 从Redis获取
        Object redisCache = redisService.get(totalCacheKey);
        if (redisCache instanceof Number count) {
            Long total = count.longValue();
            JdHotKeyStore.forceSet(totalCacheKey, total);
            return total;
        }

        return null;
    }

    /**
     * 计算所在分数段之上的所有用户总数
     */
    private long calculateCountHigher(String entityScoreRange, Map<String, Long> quantileMap) {
        // 获取分数区间列表（按分数从高到低排序）
        List<String> rangeOrder = ConfigService.SCORE_RANGES.stream()
                .sorted((a, b) -> Double.compare(b.minScore(), a.minScore()))
                .map(ConfigService.ScoreRange::suffix)
                .toList();

        long countHigher = 0;
        for (String range : rangeOrder) {
            if (range.equals(entityScoreRange)) {
                break;
            }
            countHigher += quantileMap.getOrDefault(range, 0L);
        }

        return countHigher;
    }

    /**
     * 计算在全局分数桶内的排名偏移量
     */
    private long estimatedRankOffset(EntityScoreInfo entityInfo, Map<String, Long> quantileMap) {
        // 获取用户所在分数区间在全局的总用户数
        long globalRangeCount = quantileMap.getOrDefault(entityInfo.scoreRange.suffix(), 0L);

        if (globalRangeCount <= 0 || entityInfo.rangeCount <= 0) {
            return 0L;
        }

        // 计算线性位置比例：用户在实例内的排名 / 实例内该区间总数
        double positionRatio = (double) entityInfo.rankInRange / entityInfo.rangeCount;

        // 估算在全局分数桶内的排名偏移量
        return Math.round(positionRatio * globalRangeCount);
    }

    /**
     * 计算用户的全局排名
     */
    private int calculateGlobalRank(EntityScoreInfo entityInfo, String leaderboardKey) {
        // 获取分数区间统计数据
        Map<String, Long> quantileMap = getQuantileData(leaderboardKey);
        if (quantileMap == null || quantileMap.isEmpty()) {
            return 0;
        }

        // 计算高于用户所在分数区间的总用户数
        long countHigher = calculateCountHigher(entityInfo.scoreRange.suffix(), quantileMap);

        // 计算用户在所在分数区间内的全局排名偏移
        long rankOffset = calculateRankOffsetInRange(entityInfo, leaderboardKey);

        return Math.max(1, (int) (countHigher + rankOffset + 1)); // 1-based排名
    }

    /**
     * 计算用户在所在分数区间内的排名偏移
     */
    private long calculateRankOffsetInRange(EntityScoreInfo entityInfo, String leaderboardKey) {
        // 并发查询所有实例
        List<CompletableFuture<Long>> futures = new ArrayList<>();

        for (int i = 0; i < instanceCount; i++) {
            final int instanceIndex = i;
            CompletableFuture<Long> future = CompletableFuture.supplyAsync(() -> {
                String zsetKey = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey +
                        ":" + instanceIndex + ":" + entityInfo.scoreRange.suffix();
                try {
                    // 查询分数严格高于用户的成员数量
                    return redisService.zSetCount(zsetKey, entityInfo.score + 1e-12, Double.MAX_VALUE);
                } catch (Exception e) {
                    log.warn("查询分数区间排名失败: instance={}, key={}", instanceIndex, zsetKey, e);
                    return 0L;
                }
            }, executorService);
            futures.add(future);
        }

        // 等待所有查询完成并汇总结果
        return futures.stream()
                .mapToLong(future -> {
                    try {
                        return future.get();
                    } catch (InterruptedException e) {
                        log.warn("获取分数区间排名结果失败", e);
                        Thread.currentThread().interrupt();
                        throw new ApiException(ResultCode.QUERY_RANK_OFFSET_FAILED);
                    } catch (Exception e) {
                        log.warn("获取分数区间排名结果失败", e);
                        throw new ApiException(ResultCode.QUERY_RANK_OFFSET_FAILED);
                    }

                })
                .sum();
    }

    /**
     * 计算需要查询的分数范围
     */
    private ScoreQueryRange calculateQueryRange(EntityScoreInfo entityInfo) {
        double score = entityInfo.score;

        // 估算需要的分数范围以获取足够的邻居
        double scoreBuffer = score * scoreBufferRatio;
        // 防止buffer过小
        double minScore = Math.clamp(score - scoreBuffer, 0, entityInfo.scoreRange.minScore());
        double maxScore = Math.max(score + scoreBuffer, entityInfo.scoreRange.maxScore());

        // 确定涉及的分数区间
        Set<String> involvedRanges = new HashSet<>();
        for (ConfigService.ScoreRange range : ConfigService.SCORE_RANGES) {
            if (!(maxScore < range.minScore() || minScore >= range.maxScore())) {
                involvedRanges.add(range.suffix());
            }
        }

        return new ScoreQueryRange(minScore, maxScore, involvedRanges);
    }

    /**
     * 并发查询所有实例中分数范围内的用户
     */
    private List<RankedMember> queryMemberInRange(String leaderboardKey, ScoreQueryRange queryRange) {
        if (queryRange == null || queryRange.involvedRanges() == null || queryRange.involvedRanges().isEmpty()) {
            return Collections.emptyList();
        }

        List<CompletableFuture<List<RankedMember>>> futures = java.util.stream.IntStream
                .range(0, instanceCount)
                .mapToObj(idx -> CompletableFuture.supplyAsync(
                        () -> fetchMembersForInstance(leaderboardKey, queryRange, idx),
                        executorService))
                .toList();

        List<RankedMember> allMembers = futures.stream()
                .flatMap(f -> {
                    try {
                        return f.get().stream();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        log.warn("获取成员分数分布", e);
                        throw new ApiException(ResultCode.QUERY_SCORE_DISTRIBUTION_FAILED);
                    } catch (Exception e) {
                        log.warn("获取成员分数分布", e);
                        throw new ApiException(ResultCode.QUERY_SCORE_DISTRIBUTION_FAILED);
                    }
                })
                .toList();

        assignScoreRanges(allMembers);
        return allMembers;
    }

    // 单实例成员获取逻辑（供范围查询使用）
    private List<RankedMember> fetchMembersForInstance(String leaderboardKey,
                                                       ScoreQueryRange queryRange,
                                                       int instanceIndex) {
        List<RankedMember> instanceMembers = new ArrayList<>();
        for (String rangeSuffix : queryRange.involvedRanges()) {
            String zsetKey = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey +
                    ":" + instanceIndex + ":" + rangeSuffix;
            try {
                List<ZSetMember> members = redisService.zsetRangeByScoreWithScores(
                        zsetKey, queryRange.minScore(), queryRange.maxScore(), 0, -1);
                if (members != null && !members.isEmpty()) {
                    for (ZSetMember m : members) {
                        instanceMembers.add(new RankedMember(m.getValue(), m.getScore(), rangeSuffix, instanceIndex));
                    }
                }
            } catch (Exception e) {
                log.warn("查询分数范围成员失败: instance={}, range={}", instanceIndex, rangeSuffix, e);
            }
        }
        return instanceMembers;
    }

    // 补全缺失的分数区间标识
    private void assignScoreRanges(List<RankedMember> members) {
        if (members == null || members.isEmpty()) return;
        for (RankedMember member : members) {
            if (member.scoreRange == null || member.scoreRange.isEmpty()) {
                for (ConfigService.ScoreRange range : ConfigService.SCORE_RANGES) {
                    if (member.score >= range.minScore() && member.score < range.maxScore()) {
                        member.setScoreRange(range.suffix());
                        break;
                    }
                }
            }
        }
    }

    /**
     * 确保邻居列表完整，必要时进行跨桶查询
     */
    private List<RankedMember> completeNeighbors(List<RankedMember> candidateMembers,
                                                 EntityScoreInfo entityInfo, String leaderboardKey) {
        // 按分数排序
        candidateMembers.sort((a, b) -> Double.compare(b.score, a.score));

        // 找到用户在候选列表中的位置
        int index = -1;
        for (int i = 0; i < candidateMembers.size(); i++) {
            if (candidateMembers.get(i).entityId.equals(entityInfo.entityId)) {
                index = i;
                break;
            }
        }

        List<RankedMember> result = new ArrayList<>(candidateMembers);

        // 检查上方邻居是否足够
        int neededAbove = contextSize - index;
        if (neededAbove > 0) {
            List<RankedMember> additionalAbove = queryAdditionalNeighbors(
                    leaderboardKey, entityInfo.score, true, neededAbove);
            result.addAll(0, additionalAbove);
        }

        // 检查下方邻居是否足够
        int neededBelow = contextSize - (candidateMembers.size() - index - 1);
        if (neededBelow > 0) {
            List<RankedMember> additionalBelow = queryAdditionalNeighbors(
                    leaderboardKey, entityInfo.score, false, neededBelow);
            result.addAll(additionalBelow);
        }

        // 去重并重新排序
        Map<Long, RankedMember> uniqueMembers = new LinkedHashMap<>();
        for (RankedMember member : result) {
            uniqueMembers.put(member.entityId, member);
        }

        List<RankedMember> finalResult = new ArrayList<>(uniqueMembers.values());
        finalResult.sort((a, b) -> Double.compare(b.score, a.score));

        return finalResult;
    }

    /**
     * 查询额外的邻居成员（跨桶查询）
     */
    private List<RankedMember> queryAdditionalNeighbors(String leaderboardKey, double entityScore,
                                                        boolean above, int neededCount) {
        List<RankedMember> additionalMembers = new ArrayList<>();

        // 确定查询的分数区间
        List<ConfigService.ScoreRange> targetRanges = new ArrayList<>();
        if (above) {
            // 查询更高分数区间
            for (ConfigService.ScoreRange range : ConfigService.SCORE_RANGES) {
                if (range.minScore() > entityScore) {
                    targetRanges.add(range);
                }
            }
            // 按分数从低到高排序
            targetRanges.sort(Comparator.comparing(ConfigService.ScoreRange::minScore));
        } else {
            // 查询更低分数区间
            for (ConfigService.ScoreRange range : ConfigService.SCORE_RANGES) {
                if (range.maxScore() <= entityScore) {
                    targetRanges.add(range);
                }
            }
            // 按分数从高到低排序
            targetRanges.sort((a, b) -> Double.compare(b.maxScore(), a.maxScore()));
        }

        // 逐个区间查询，直到获取足够的邻居
        for (ConfigService.ScoreRange range : targetRanges) {
            if (additionalMembers.size() >= neededCount) {
                break;
            }

            List<RankedMember> rangeMembers = queryMemberInRange(leaderboardKey, range, above,
                    neededCount - additionalMembers.size());
            additionalMembers.addAll(rangeMembers);
        }

        return additionalMembers;
    }

    /**
     * 查询指定分数区间内的成员
     */
    private List<RankedMember> queryMemberInRange(String leaderboardKey, ConfigService.ScoreRange range,
                                                  boolean fromTop, int maxCount) {
        if (range == null || maxCount <= 0) return Collections.emptyList();
        String rangeSuffix = range.suffix();
        Comparator<RankedMember> cmp = fromTop
                ? Comparator.comparingDouble(r -> r.score)
                : (a, b) -> Double.compare(b.score, a.score);

        List<CompletableFuture<List<RankedMember>>> futures = java.util.stream.IntStream
                .range(0, instanceCount)
                .mapToObj(i -> CompletableFuture.supplyAsync(
                        () -> fetchRangeMembers(leaderboardKey, rangeSuffix, fromTop, maxCount, i),
                        executorService))
                .toList();

        try {
            return futures.stream()
                    .map(f -> {
                        try {
                            return f.get();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new ApiException(ResultCode.QUERY_SCORE_RANGE_FAILED);
                        } catch (ExecutionException e) {
                            throw new ApiException(ResultCode.QUERY_SCORE_RANGE_FAILED);
                        }
                    })
                    .flatMap(List::stream)
                    .sorted(cmp)
                    .limit(maxCount)
                    .toList();
        } catch (ApiException e) {
            log.warn("聚合分数区间成员失败: key={}, range={}", leaderboardKey, rangeSuffix, e);
            return Collections.emptyList();
        }
    }

    // 抽取单实例成员获取逻辑
    private List<RankedMember> fetchRangeMembers(String leaderboardKey, String rangeSuffix,
                                                 boolean fromTop, int maxCount, int instanceIndex) {
        String zsetKey = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey + ":" + instanceIndex + ":" + rangeSuffix;
        try {
            List<ZSetMember> raw = fromTop
                    ? redisService.zSetRangeWithScores(zsetKey, 0L, maxCount - 1L)
                    : redisService.zSetReverseRangeWithScores(zsetKey, 0L, maxCount - 1L);
            if (raw == null || raw.isEmpty()) return Collections.emptyList();
            List<RankedMember> converted = new ArrayList<>(raw.size());
            for (ZSetMember m : raw) {
                converted.add(new RankedMember(m.getValue(), m.getScore(), rangeSuffix, instanceIndex));
            }
            return converted;
        } catch (Exception e) {
            log.warn("实例查询失败: instance={}, key={}, range={}", instanceIndex, zsetKey, rangeSuffix, e);
            return Collections.emptyList();
        }
    }

    /**
     * 创建排行榜成员VO（从RankedMember）
     */
    private LeaderboardMemberVo createMemberVo(RankedMember member, int globalRank) {
        String memberKey = CacheKeyPrefix.LEADERBOARD_MEMBER_META_PREDIX + member.entityId;

        try {
            // 先从缓存获取成员信息
            Object memberObj = redisService.get(memberKey);

            if (memberObj instanceof MemberVo(Long memberId, String memberName)) {
                return new LeaderboardMemberVo(memberId, memberName, member.score.intValue(), globalRank);
            }

            // 缓存不存在，从数据库加载
            UmsMember dbMember = databaseService.loadMember(member.entityId);
            if (dbMember != null) {
                MemberVo memberVo = new MemberVo(dbMember.getId(), dbMember.getUsername());
                redisService.set(memberKey, memberVo);
                return new LeaderboardMemberVo(dbMember.getId(), dbMember.getUsername(),
                        member.score.intValue(), globalRank);
            }

            return new LeaderboardMemberVo(member.entityId, "Unknown", member.score.intValue(), globalRank);

        } catch (Exception e) {
            log.error("创建LeaderboardMemberVo失败: id={}", member.entityId, e);
            return new LeaderboardMemberVo(member.entityId, "Error", member.score.intValue(), globalRank);
        }
    }

    /**
     * 获取分数和所在分数区间
     */
    private EntityScoreInfo getEntityInfo(Long memberId, String leaderboardKey) {
        if (memberId == null) {
            return null;
        }

        // 所在的Redis实例
        int instanceIndex = Math.abs(memberId.hashCode()) % instanceCount;

        // 获取用户位置映射
        String entityLocationKey = CacheKeyPrefix.LEADERBOARD_MEMBER_LOCATION_PREDIX + leaderboardKey;
        Object rangeSuffixObj = redisService.hGet(entityLocationKey, String.valueOf(memberId));

        if (!(rangeSuffixObj instanceof String rangeSuffix) || rangeSuffix.isEmpty()) {
            return null; // 用户不在榜单中
        }

        // 构建ZSET键
        String zsetKey = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey +
                ":" + instanceIndex + ":" + rangeSuffix;

        try {
            // 获取用户分数
            Double score = redisService.zSetScore(zsetKey, memberId.intValue());
            if (score == null) {
                return null;
            }

            // 获取用户在当前分数区间内的排名（降序，0-based）
            Long rankInRange = redisService.zSetReverseRank(zsetKey, memberId.intValue());
            if (rankInRange == null) {
                return null;
            }

            // 获取当前分数区间的用户总数
            Long rangeCount = redisService.zSetCard(zsetKey);
            if (rangeCount == null) {
                rangeCount = 0L;
            }

            ConfigService.ScoreRange scoreRange = SCORE_RANGES.getFirst();
            for (ConfigService.ScoreRange range : SCORE_RANGES) {
                if (range.suffix().equals(rangeSuffix)) {
                    scoreRange = range;
                }
            }

            return new EntityScoreInfo(memberId, score, scoreRange, instanceIndex,
                    rankInRange.intValue(), rangeCount.intValue());
        } catch (Exception e) {
            log.error("获取用户信息失败: memberId={}, zsetKey={}", memberId, zsetKey, e);
            return null;
        }
    }

    /**
     * 分数信息
     */
    private record EntityScoreInfo(
            Long entityId,          // 用户ID
            double score,           // 用户分数
            ConfigService.ScoreRange scoreRange,      // 所在分数区间
            int instanceIndex,      // 所在Redis实例索引
            int rankInRange,        // 在分数区间内的排名
            int rangeCount          // 所在实例该分数区间的总用户数
    ) {
    }

    /**
     * 分数查询范围
     */
    private record ScoreQueryRange(double minScore, double maxScore, Set<String> involvedRanges) {
    }

    /**
     * 带排名的成员信息
     */
    @Data
    private static class RankedMember {
        Long entityId;
        Double score;
        String scoreRange;
        int instanceIndex;

        public RankedMember(Long entityId, Double score, String scoreRange, int instanceIndex) {
            this.entityId = entityId;
            this.score = score;
            this.scoreRange = scoreRange;
            this.instanceIndex = instanceIndex;
        }
    }

}
