package tiktoc.leaderboard.service.impl;

import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.leaderboard.LeaderboardMemberVo;
import tiktoc.common.dto.member.MemberVo;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.service.AggregateService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.mbg.model.UmsMember;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static tiktoc.leaderboard.service.ConfigService.SCORE_RANGES;
import static tiktoc.leaderboard.service.ConfigService.SEPARATOR;


@Slf4j
@Service
public class AggregateServiceImpl implements AggregateService {

    private final RedisService redisService;
    private final DatabaseService databaseService;
    // 榜单展示top N
    @Value("${cache.top-n}")
    private int TOP_N;
    @Value("${cache.instance}")
    private Integer INSTANCE_COUNT;
    @Value("${cache.scan-count}")
    private Integer SCAN_COUNT;

    public AggregateServiceImpl(RedisService redisService, DatabaseService databaseService) {
        this.redisService = redisService;
        this.databaseService = databaseService;
    }

    // 每5分钟执行一次榜单聚合任务
    @Scheduled(cron = "0 */2 * * * ?")
    @Override
    public void aggregateLeader() {
        log.info("开始执行排行榜聚合任务，生成全局TopN列表");

        try {
            // 获取所有榜单Key
            Set<String> leaderboardKeys = getLeaderboardKeys();

            // 并行处理每个榜单的聚合
            leaderboardKeys.parallelStream().forEach(this::aggregateTopN);

            log.info("排行榜聚合任务完成，处理榜单数量: {}", leaderboardKeys.size());

        } catch (Exception e) {
            log.error("排行榜聚合任务执行失败", e);
        }
    }

    @Scheduled(cron = "0 */2 * * * ?")
    @Override

    public void aggregateQuantile() {
        log.info("开始执行分数区间统计任务");

        try {
            // 获取所有活跃的榜单Key
            Set<String> leaderboardKeys = getLeaderboardKeys();

            // 并行处理每个榜单的分数区间统计
            leaderboardKeys.parallelStream().forEach(this::doAggregateQuantile);

            log.info("分数区间统计任务完成，处理榜单数量: {}", leaderboardKeys.size());

        } catch (Exception e) {
            log.error("分数区间统计任务执行失败", e);
        }
    }

    /**
     * 聚合单个榜单的TopN数据
     */
    private void aggregateTopN(String leaderboardKey) {
        try {
            log.debug("开始聚合榜单TopN: {}", leaderboardKey);

            // 从所有分片检索头部用户
            List<CompletableFuture<List<ZSetMember>>> futures = new ArrayList<>();

            for (int instanceIndex = 0; instanceIndex < INSTANCE_COUNT; instanceIndex++) {
                final int index = instanceIndex;
                CompletableFuture<List<ZSetMember>> future = CompletableFuture.supplyAsync(() ->
                        getInstanceTopMembers(leaderboardKey, index));
                futures.add(future);
            }

            // 等待所有分片的数据返回
            List<ZSetMember> allTopMembers = futures.stream()
                    .map(CompletableFuture::join)
                    .flatMap(List::stream)
                    .toList();

            // 归并排序，生成全局TopN
            List<ZSetMember> globalTopN = allTopMembers.stream()
                    .sorted((a, b) -> Double.compare(b.getScore(), a.getScore())) // 按分数降序
                    .limit(TOP_N)
                    .collect(Collectors.toList());

            // 构建LeaderboardMemberVo列表
            List<LeaderboardMemberVo> topMembers = buildLeaderboardMemberVos(globalTopN);

            // 将TopN列表写入物化视图缓存
            writeTopNToCache(leaderboardKey, topMembers);

            log.debug("榜单TopN聚合完成: {}, 成员数量: {}", leaderboardKey, topMembers.size());

        } catch (Exception e) {
            log.error("聚合榜单TopN失败: {}", leaderboardKey, e);
        }
    }

    /**
     * 从单个实例获取TopN成员
     */
    private List<ZSetMember> getInstanceTopMembers(String leaderboardKey, int instanceIndex) {
        List<ZSetMember> instanceTopMembers = new ArrayList<>();
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey + SEPARATOR + instanceIndex + SEPARATOR;

        try {
            // 从每个分数区间收集TopN数据
            for (int i = SCORE_RANGES.size() - 1; i >= 0; i -= 1) {
                ConfigService.ScoreRange range = SCORE_RANGES.get(i);
                String zsetKey = instanceKeyPrefix + range.suffix();
                if (redisService.hasKey(zsetKey)) {
                    // 获取该ZSET的TopN成员
                    List<ZSetMember> members = redisService.zSetReverseRangeWithScores(zsetKey, 0, TOP_N - 1);
                    instanceTopMembers.addAll(members);
                    if (instanceTopMembers.size() >= TOP_N) {
                        break;
                    }
                }
            }

            // 对实例内的成员按分数排序并限制数量
            return instanceTopMembers.stream()
                    .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                    .limit(TOP_N)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取实例TopN成员失败: leaderboard={}, instance={}", leaderboardKey, instanceIndex, e);
            return new ArrayList<>();
        }
    }

    /**
     * 构建LeaderboardMemberVo列表
     */
    private List<LeaderboardMemberVo> buildLeaderboardMemberVos(List<ZSetMember> members) {
        List<LeaderboardMemberVo> result = new ArrayList<>();

        for (int i = 0; i < members.size(); i++) {
            ZSetMember member = members.get(i);
            int rank = i + 1;
            // 展示时去掉分数小数的时间编码部分
            LeaderboardMemberVo memberVo = createLeaderboardMemberVo(
                    member.getValue(), member.getScore().intValue(), rank);
            result.add(memberVo);
        }

        return result;
    }

    /**
     * 创建排行榜成员VO
     */
    private LeaderboardMemberVo createLeaderboardMemberVo(Long id, int score, int rank) {
        String memberKey = CacheKeyPrefix.LEADERBOARD_MEMBER_META_PREDIX + id;

        try {
            // 先从缓存获取成员信息
            Object memberObj = redisService.get(memberKey);

            if (memberObj instanceof MemberVo member) {
                return new LeaderboardMemberVo(member.memberId(), member.memberName(), score, rank);
            }

            // 缓存不存在，从数据库加载
            UmsMember dbMember = databaseService.loadMember(id);
            if (dbMember != null) {
                MemberVo memberVo = new MemberVo(dbMember.getId(), dbMember.getUsername());
                redisService.set(memberKey, memberVo);
                return new LeaderboardMemberVo(dbMember.getId(), dbMember.getUsername(), score, rank);
            }

            // 返回默认值
            return new LeaderboardMemberVo(id, "Unknown", score, rank);

        } catch (Exception e) {
            log.error("创建LeaderboardMemberVo失败: id={}", id, e);
            return new LeaderboardMemberVo(id, "Error", score, rank);
        }
    }

    /**
     * 将TopN列表写入物化视图缓存
     */
    private void writeTopNToCache(String leaderboardKey, List<LeaderboardMemberVo> topMembers) {
        if (topMembers == null) {
            topMembers = new ArrayList<>();
        }
        String cacheKey = CacheKeyPrefix.LEADERBOARD_TOP_CACHE_PREDIX + leaderboardKey;

        try {
            // 写入Redis缓存
            redisService.set(cacheKey, topMembers);

            // 写入JdHotKey本地缓存
            JdHotKeyStore.forceSet(cacheKey, topMembers);

            log.debug("TopN数据已写入缓存: key={}, size={}", cacheKey, topMembers.size());

        } catch (Exception e) {
            log.error("写入TopN缓存失败: key={}", cacheKey, e);
        }
    }

    /**
     * 聚合单个榜单的分数区间统计数据
     */
    private void doAggregateQuantile(String leaderboardKey) {
        try {
            log.debug("开始聚合榜单分数区间统计: {}", leaderboardKey);

            Map<String, Long> quantileMap = new ConcurrentHashMap<>();
            long totalMembers = 0;

            // 并发统计各实例各分数区间的人数
            List<CompletableFuture<Map<String, Long>>> futures = new ArrayList<>();

            for (int instanceIndex = 0; instanceIndex < INSTANCE_COUNT; instanceIndex++) {
                final int index = instanceIndex;
                CompletableFuture<Map<String, Long>> future = CompletableFuture.supplyAsync(() ->
                        getInstanceQuantile(leaderboardKey, index));
                futures.add(future);
            }

            // 聚合所有实例的统计数据
            for (CompletableFuture<Map<String, Long>> future : futures) {
                Map<String, Long> instanceData = future.join();
                for (Map.Entry<String, Long> entry : instanceData.entrySet()) {
                    quantileMap.merge(entry.getKey(), entry.getValue(), Long::sum);
                    totalMembers += entry.getValue();
                }
            }

            // 写入分数区间统计缓存
            writeQuantileToCache(leaderboardKey, quantileMap, totalMembers);

            log.debug("榜单分数区间统计完成: {}, 总人数: {}", leaderboardKey, totalMembers);

        } catch (Exception e) {
            log.error("聚合榜单分数区间统计失败: {}", leaderboardKey, e);
        }
    }

    /**
     * 获取单个实例的分数区间统计数据
     */
    private Map<String, Long> getInstanceQuantile(String leaderboardKey, int instanceIndex) {
        Map<String, Long> quantileData = new HashMap<>();
        String instanceKeyPrefix = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderboardKey + SEPARATOR + instanceIndex + SEPARATOR;

        try {
            List<Object> resultList = redisService.executePipelined(
                    connection -> {
                        for (ConfigService.ScoreRange range : SCORE_RANGES) {
                            String zsetKey = instanceKeyPrefix + range.suffix();
                            connection.zSetCommands().zCount(zsetKey.getBytes(), Double.MIN_VALUE, Double.MAX_VALUE);
                        }
                        return null;
                    }
            );
            for (int i = 0; i < SCORE_RANGES.size(); i++) {
                ConfigService.ScoreRange range = SCORE_RANGES.get(i);
                Long count = (resultList.get(i) instanceof Long c) ? c : 0L;
                quantileData.put(range.suffix(), count);
            }

        } catch (Exception e) {
            log.error("获取实例分数区间统计失败: leaderboard={}, instance={}", leaderboardKey, instanceIndex, e);
            // 返回空数据
            for (ConfigService.ScoreRange range : SCORE_RANGES) {
                quantileData.put(range.suffix(), 0L);
            }
        }

        return quantileData;
    }

    /**
     * 将分数区间统计写入缓存
     */
    private void writeQuantileToCache(String leaderboardKey, Map<String, Long> quantileMap, long totalMembers) {

        if (quantileMap == null) {
            quantileMap = new HashMap<>();
        }
        if (totalMembers < 0) {
            totalMembers = 0;
        }
        String quantileCacheKey = CacheKeyPrefix.LEADERBOARD_QUANTILE_CACHE_PREDIX + leaderboardKey;
        String totalCacheKey = CacheKeyPrefix.LEADERBOARD_TOTAL_CACHE_PREDIX + leaderboardKey;

        try {
            // 写入Redis缓存
            redisService.set(quantileCacheKey, quantileMap);
            redisService.set(totalCacheKey, totalMembers);

            // 写入JdHotKey本地缓存
            JdHotKeyStore.forceSet(quantileCacheKey, quantileMap);
            JdHotKeyStore.forceSet(totalCacheKey, totalMembers);

            log.debug("分数区间统计已写入缓存: quantileKey={}, totalKey={}, total={}",
                    quantileCacheKey, totalCacheKey, totalMembers);

        } catch (Exception e) {
            log.error("写入分数区间统计缓存失败: leaderboard={}", leaderboardKey, e);
        }
    }

    /**
     * 获取所有榜单Key
     */
    private Set<String> getLeaderboardKeys() {
        try {
            // 通过扫描Redis中的榜单数据Key来获取活跃榜单
            Set<String> leaderboardKeys = new HashSet<>();
            String pattern = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + "*";
            Set<String> keys = redisService.scanKey(pattern, SCAN_COUNT);

            for (String key : keys) {
                // 从key中提取榜单标识
                // LEADERBOARD_DATA_PREDIX + leaderboardKey + ":" + instanceIndex + ":" + rangeSuffix
                String[] parts = key.replace(CacheKeyPrefix.LEADERBOARD_DATA_PREDIX, "").split(SEPARATOR);
                if (parts.length >= 3) {
                    // 去掉实例索引和分数区间后缀
                    String leaderboardKey = String.join(SEPARATOR, Arrays.copyOf(parts, parts.length - 2));
                    leaderboardKeys.add(leaderboardKey);
                }
            }

            return leaderboardKeys;

        } catch (Exception e) {
            log.error("获取活跃榜单Key失败", e);
            return new HashSet<>();
        }
    }


}
