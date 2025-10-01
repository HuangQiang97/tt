//package tiktoc.task.follow;
//
//
//import com.github.pagehelper.Page;
//import com.github.pagehelper.PageHelper;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.data.redis.serializer.RedisSerializer;
//import org.springframework.scheduling.annotation.Scheduled;
//import org.springframework.stereotype.Component;
//import tiktoc.common.constant.CacheKeyPrefix;
//import tiktoc.common.service.RedisService;
//import tiktoc.common.util.FollowUtil;
//import tiktoc.mbg.mapper.UmsFollowedMapper;
//import tiktoc.mbg.model.UmsFollowed;
//import tiktoc.mbg.model.UmsFollowedExample;
//import tiktoc.mbg.model.UmsFollowing;
//
//import java.util.*;
//import java.util.stream.Collectors;
//
///**
// * 定时任务执行热门用户统计
// *
// * @author huangqiang 2025/5/18 下午7:33
// * @version 1.0
// * @since 1.0
// */
//@Slf4j
//@Component
//public class HotMemberIdentificationTask {
//
//    private final RedisService redisService;
//    private final UmsFollowedMapper relationsMapper;
//    @Value("${tasks.hot-member.threshold}")
//    private int MIN_FAN_COUNT_THRESHOLD;
//    @Value("${tasks.hot-member.batch-size}")
//    private int BATCH_SIZE;
//    @Value("${tasks.hot-member.counter-size}")
//    private int FOLLOWED_COUNTER_SIZE;
//
//    @Autowired
//    public HotMemberIdentificationTask(RedisService redisService, UmsFollowedMapper relationsMapper) {
//        this.redisService = redisService;
//        this.relationsMapper = relationsMapper;
//    }
//
//    /**
//     * 定时执行一次热门用户识别任务
//     */
//    @Scheduled(fixedRateString = "${tasks.hot-member.update-rate}")
//    public void identifyHotMembers() {
//        log.info("Starting hot member identification task...");
//
//        // 当前的热门用户
//        Set<Long> prevHotMembers = new HashSet<>();
//        Set<Object> rawHotMembers = redisService.setMembers(CacheKeyPrefix.HOT_MEMBER_PREFIX);
//        if (rawHotMembers != null) {
//            prevHotMembers = rawHotMembers.stream().map(Object::toString).map(Long::parseLong).collect(Collectors.toSet());
//        }
//        // 识别新的热门用户
//        Set<Long> newHotMembers = findHotMember();
//        if (newHotMembers == null) {
//            return;
//        }
//        // 更新热门用户缓存
//        updateDiffHotMember(newHotMembers, prevHotMembers);
//
//
//        log.info("Hot member identification task completed. Current hot members: {}.", newHotMembers.size());
//    }
//
//    /**
//     * 删除之前是热门用户，当前不是热门用户，新加入之前不是热门用户，当前是热门用户
//     */
//    private void updateDiffHotMember(Set<Long> newHotMembers, Set<Long> prevHotMembers) {
//        // 之前不是热门用户，当前是热门用户
//        Set<Long> newlyHotMembers = new HashSet<>(newHotMembers);
//        newlyHotMembers.removeAll(prevHotMembers);
//
//        // 之前是热门用户，当前不是热门用户
//        Set<Long> noLongerHotMembers = new HashSet<>(prevHotMembers);
//        noLongerHotMembers.removeAll(newHotMembers);
//
//        // 处理新晋热门用户,初始化其活跃粉丝列表
//        if (!newlyHotMembers.isEmpty()) {
//            redisService.setAdd(CacheKeyPrefix.HOT_MEMBER_PREFIX, (Object[]) newlyHotMembers.stream().map(String::valueOf).toArray(String[]::new));
//            log.info("Newly identified hot members ({}): {}", newlyHotMembers.size(), newlyHotMembers);
//        }
//        // 处理不再是热门的用户,清理其活跃粉丝列表
//        if (!noLongerHotMembers.isEmpty()) {
//            redisService.setRemove(CacheKeyPrefix.HOT_MEMBER_PREFIX, (Object[]) noLongerHotMembers.stream().map(String::valueOf).toArray(String[]::new));
//            log.info("Members no longer hot ({}): {}", noLongerHotMembers.size(), noLongerHotMembers);
//        }
//        // 设置永不过期
//        redisService.expire(CacheKeyPrefix.HOT_MEMBER_PREFIX, Integer.MAX_VALUE);
//    }
//
//    public Set<Long> findHotMember() {
//        log.info("开始执行粉丝数统计任务 (使用 {} 个Redis hash分片)...", FOLLOWED_COUNTER_SIZE);
//        long startTime = System.currentTimeMillis();
//
//        // 流失读取数据库，在Redis中计数
//        String keyPrefix = CacheKeyPrefix.FOLLOWED_COUNTER_REBUILD_PREFIX + System.currentTimeMillis();
//        streamFollowedCount(keyPrefix);
//        // 统计热门用户
//        Set<Long> hotMembers = filterHotMember(keyPrefix);
//
//        log.info("统计完成，粉丝数大于 {} 的用户共有 {} 个", MIN_FAN_COUNT_THRESHOLD, hotMembers.size());
//        long endTime = System.currentTimeMillis();
//        log.info("粉丝数统计任务结束，总耗时: {} ms", (endTime - startTime));
//
//        // 删除缓存
//        for (int i = 0; i < FOLLOWED_COUNTER_SIZE; i++) {
//            String shardKey = buildShardKey(keyPrefix, i);
//            redisService.del(shardKey);
//        }
//
//        return hotMembers;
//    }
//
//    /**
//     * 流失读取数据库，在Redis中计数
//     */
//    private void streamFollowedCount(String keyPrefix) {
//        int batchCount = 1;
//        while (true) {
//            log.info("正在处理第 {} 批数据...", batchCount);
//            List<UmsFollowed> relationsBatch = loadRelationsBatch(batchCount, BATCH_SIZE);
//
//            if (relationsBatch == null || relationsBatch.isEmpty()) {
//                log.info("没有更多关注关系数据，处理结束。");
//                break;
//            }
//
//            // 按hash分片聚合
//            Map<Integer, Map<Long, Long>> shardedBatchFollowedCount = new HashMap<>();
//            for (UmsFollowed record : relationsBatch) {
//                Long followedId = FollowUtil.extractMember0(record.getId());
//                int shardIndex = getShardIndex(followedId);
//
//                shardedBatchFollowedCount
//                        .computeIfAbsent(shardIndex, k -> new HashMap<>())
//                        .merge(followedId, 1L, Long::sum);
//            }
//
//            // Pipelined 执行批量 HINCRBY 到不同的分片
//            RedisSerializer<String> serializer = redisService.getKeySerializer();
//            redisService.executePipelined(connection -> {
//                for (Map.Entry<Integer, Map<Long, Long>> shardEntry : shardedBatchFollowedCount.entrySet()) {
//                    String shardKey = buildShardKey(keyPrefix, shardEntry.getKey());
//                    byte[] rawShardKey = Objects.requireNonNull(serializer.serialize(shardKey));
//
//                    for (Map.Entry<Long, Long> entry : shardEntry.getValue().entrySet()) {
//                        String followedId = String.valueOf(entry.getKey());
//                        byte[] rawFollowedId = Objects.requireNonNull(serializer.serialize(followedId));
//                        long countInBatch = entry.getValue();
//                        connection.hashCommands().hIncrBy(rawShardKey, rawFollowedId, countInBatch);
//                    }
//                }
//                return null;
//            });
//
//            if (relationsBatch.size() < BATCH_SIZE) {
//                log.info("已到达最后一批数据，处理结束。");
//                break;
//            }
//            batchCount++;
//        }
//    }
//
//    /**
//     * 从Redis中过滤出符合条件的用户
//     */
//    private Set<Long> filterHotMember(String keyPrefix) {
//        log.info("开始从 {} 个Redis hash分片中筛选粉丝数大于 {} 的用户...", FOLLOWED_COUNTER_SIZE, MIN_FAN_COUNT_THRESHOLD);
//        Set<Long> hotMembers = new HashSet<>();
//
//        // 遍历所有分片
//        for (int i = 0; i < FOLLOWED_COUNTER_SIZE; i++) {
//            String shardKey = buildShardKey(keyPrefix, i);
//            Map<String, Object> countMap = redisService.scanHashEntry(shardKey, BATCH_SIZE);
//
//            for (Map.Entry<String, Object> countEntry : countMap.entrySet()) {
//                long followedCount = Long.parseLong(countEntry.getValue().toString());
//                if (followedCount > MIN_FAN_COUNT_THRESHOLD) {
//                    hotMembers.add(Long.valueOf(countEntry.getKey()));
//                    log.info("用户 {} 粉丝数 {} (分片 {})", countEntry.getKey(), followedCount, i);
//                }
//            }
//        }
//
//        return hotMembers;
//    }
//
//    private String buildShardKey(String prefix, int shardIndex) {
//        return prefix + "_" + shardIndex;
//    }
//
//    /**
//     * 根据用户ID计算应该分配到哪个分片
//     */
//    private int getShardIndex(Long memberId) {
//        return Math.abs(memberId.hashCode()) % FOLLOWED_COUNTER_SIZE;
//    }
//
//    /**
//     * 分批从数据库加载关注关系数据
//     */
//    private List<UmsFollowed> loadRelationsBatch(int pageNum, int pageSize) {
//        try (Page<UmsFollowing> ignored = PageHelper.startPage(pageNum, pageSize)) {
//            UmsFollowedExample example = new UmsFollowedExample();
//            example.setOrderByClause("id ASC");
//            return relationsMapper.selectByExample(example);
//        }
//    }
//
//}