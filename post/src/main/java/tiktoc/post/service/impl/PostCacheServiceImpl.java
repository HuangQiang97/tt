package tiktoc.post.service.impl;

import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostCacheService;
import tiktoc.post.service.PostDatabaseService;

import java.util.*;

/**
 * post缓存服务
 */
@Slf4j
@Service
public class PostCacheServiceImpl implements PostCacheService {
    private final RedisService redisService;
    private final PostDatabaseService databaseService;
    private final MemberFilter likeFilter;
    @DubboReference(
            interfaceClass = FollowCacheService.class,
            version = "1.0.0",
            timeout = 5000,
            check = false,
            retries = 2,
            group = "default"
    )
    private FollowCacheService followCacheService;
    @Value("${feed.page-size}")
    private int pageSize;

    @Autowired
    public PostCacheServiceImpl(RedisService redisService, PostDatabaseService databaseService, MemberFilter likeFilter) {
        this.redisService = redisService;
        this.databaseService = databaseService;
        this.likeFilter = likeFilter;

    }

    private static void checkExist(List<Long> absentLocalCacheMemberIds, List<Object> absentMemberIdsObject, List<Long> existRedisCacheMemberIds, List<Long> absentRedisCacheMemberIds) {
        for (int i = 0; i < absentLocalCacheMemberIds.size(); i++) {
            Long memberId = absentLocalCacheMemberIds.get(i);
            if (absentMemberIdsObject.get(i) instanceof Boolean exists && Boolean.TRUE.equals(exists)) {
                existRedisCacheMemberIds.add(memberId);
            } else {
                absentRedisCacheMemberIds.add(memberId);
            }
        }
    }

    /**
     * 从Redis获得发件箱post集合哈希，用于与本地缓存的发件箱比较
     */
    @Override
    public int outboxPostHashFromRedis(Long memberId) {
        String outboxHashKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_CHECKSUM_PREFIX + memberId;
        if (Boolean.FALSE.equals(redisService.hasKey(outboxHashKey))) {
            databaseService.initOutbox(memberId);
        }
        if (redisService.get(outboxHashKey) instanceof Integer hash) {
            return hash;
        }
        return -1;
    }

    /**
     * 从Redis加载发件箱postId
     */
    private List<ZSetMember> outboxPostIdFromRedis(Long memberId) {
        String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
        if (Boolean.TRUE.equals(redisService.hasKey(outboxKey))) {
            return redisService.zSetRangeByScoreDesc(outboxKey, 0, Double.MAX_VALUE, Integer.MAX_VALUE);

        }
        // redis不存在则数据库查询后放入redis
        return databaseService.initOutbox(memberId).stream()
                .map(postPublish -> new ZSetMember(postPublish.getId(), (double) postPublish.getCreateTime().getTime()))
                .toList();
    }

    /**
     * 从Redis加载用户已发布过的Post内容，用于更新本地缓存的发件箱和查询发件箱时本地无缓存的场景
     */
    @Override
    public List<PostPublish> outboxPostFromRedis(Long memberId) {
        // 获得发件箱postId
        List<Long> postIds = outboxPostIdFromRedis(memberId).stream()
                .map(ZSetMember::getValue)
                .toList();
        // 获得发件箱post内容
        return (redisService.multiGet(postIds.stream()
                        .map(postId -> CacheKeyPrefix.POST_CONTENT_PREFIX + postId)
                        .toList())
                .stream().map(item -> {
                    if (item instanceof PostPublish postPublish) {
                        return postPublish;
                    }
                    return null;
                }).filter(Objects::nonNull)
                .sorted(Comparator.comparing(PostPublish::getCreateTime).reversed())
                .toList()
        );
    }

    /**
     * 获得收件箱中maxTimestamp之前最新PAGE_SIZE条内容
     */
    @Override
    public List<PostPublish> inboxPost(Long memberId, Long maxTimestamp) {
        // 获得发件箱postId
        String inboxKey = CacheKeyPrefix.MEMBER_POST_INBOX_PREFIX + memberId;
        // 使用开区间，排除等于maxTimestamp的帖子
        List<ZSetMember> inboxIds = redisService.zSetRangeByScoreDesc(inboxKey, 0,
                maxTimestamp == Long.MAX_VALUE ? maxTimestamp : maxTimestamp - 0.1, pageSize);
        if (inboxIds == null || inboxIds.isEmpty()) {
            return Collections.emptyList();
        }
        // 获得发件箱post内容
        Map<Long, PostPublish> postPublish = postPublishBatch(inboxIds.stream().map(ZSetMember::getValue).toList());
        return postPublish.values().stream().sorted(
                Comparator.comparing(PostPublish::getCreateTime).reversed()).toList();
    }

    /**
     * 批量查询Post内容
     */
    @Override
    public Map<Long, PostPublish> postPublishBatch(List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, PostPublish> postPublishes = HashMap.newHashMap(postIds.size());
        // 查询本地缓存
        List<Long> absentLocalCachePostIds = new ArrayList<>();
        for (Long postId : postIds) {
            String key = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;
            Object postPublishObject = JdHotKeyStore.getValue(key);
            if (postPublishObject instanceof PostPublish postPublish) {
                postPublishes.put(postId, postPublish);
            } else {
                absentLocalCachePostIds.add(postId);
            }
        }

        // 尝试从redis获取
        List<Long> absentRedisCachePostIds = new ArrayList<>();
        List<Long> existRedisCachePostIds = new ArrayList<>();

        RedisSerializer<String> serializer = redisService.getKeySerializer();
        List<Object> absentPostIdsObject = redisService.executePipelined(connection -> {
            for (Long postId : absentLocalCachePostIds) {
                String key = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;
                connection.keyCommands().exists(Objects.requireNonNull(serializer.serialize(key)));
            }
            return null;
        });
        checkExist(absentLocalCachePostIds, absentPostIdsObject, existRedisCachePostIds, absentRedisCachePostIds);

        // 从数据库回源
        databaseService.initPostPublishBatch(absentRedisCachePostIds).forEach(
                (postId, postPublish) -> {
                    postPublishes.put(postId, postPublish);
                    // 加入本地缓存
                    String key = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;
                    JdHotKeyStore.smartSet(key, postPublish);
                }
        );

        // 获取本地缓存缺失部分
        List<Object> postPublishObject = redisService.executePipelined(connection -> {
            for (Long postId : existRedisCachePostIds) {
                String key = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;
                // 不包含 maxTimestamp 本身
                connection.commands().get(
                        Objects.requireNonNull(serializer.serialize(key)));
            }
            return null;
        });
        for (int i = 0; i < existRedisCachePostIds.size(); i += 1) {
            Long postId = existRedisCachePostIds.get(i);
            Object postPublishObj = postPublishObject.get(i);
            if (postPublishObj instanceof PostPublish postPublish) {
                postPublishes.put(postId, postPublish);
                // 加入本地缓存
                String key = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;
                JdHotKeyStore.smartSet(key, postPublish);
            }
        }

        return postPublishes;
    }

    private void saveToLocalCache(Long memberId, List<PostPublish> postPublishes) {
        // 发件箱加入本地缓存
        String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
        JdHotKeyStore.smartSet(outboxKey, postPublishes);
        // 内容加入本地缓存
        postPublishes.forEach(post -> {
            String contentKey = CacheKeyPrefix.POST_CONTENT_PREFIX + post.getId();
            JdHotKeyStore.smartSet(contentKey, post);
        });
    }

    /**
     * 从发件箱批量获得post
     */
    @Override
    public List<PostPublish> outboxPostBatch(List<Long> memberIds, Long maxTimestamp) {
        if (memberIds == null || memberIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<PostPublish> outboxEntries = new ArrayList<>();
        List<Long> absentLocalCacheMemberIds = processLocalCache(memberIds, maxTimestamp, outboxEntries);

        if (absentLocalCacheMemberIds.isEmpty()) {
            return outboxEntries;
        }

        processRemoteCache(absentLocalCacheMemberIds, maxTimestamp, outboxEntries);
        return outboxEntries;
    }

    /**
     * 处理本地缓存，返回本地缓存缺失的成员ID列表
     */
    private List<Long> processLocalCache(List<Long> memberIds, Long maxTimestamp, List<PostPublish> outboxEntries) {
        List<Long> absentLocalCacheMemberIds = new ArrayList<>();

        for (Long memberId : memberIds) {
            String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
            Object outboxObject = JdHotKeyStore.getValue(outboxKey);

            if (outboxObject instanceof List<?> outboxList) {
                addPostsFromLocalCache(outboxList, maxTimestamp, outboxEntries);
            } else {
                absentLocalCacheMemberIds.add(memberId);
            }
        }
        return absentLocalCacheMemberIds;
    }

    /**
     * 从本地缓存列表中添加符合条件的帖子
     */
    private void addPostsFromLocalCache(List<?> outboxList, Long maxTimestamp, List<PostPublish> outboxEntries) {
        int readCount = 0;
        for (Object item : outboxList) {
            if (readCount >= pageSize) {
                break;
            }
            if (item instanceof PostPublish postPublish &&
                    postPublish.getCreateTime().getTime() < maxTimestamp) {
                outboxEntries.add(postPublish);
                readCount++;
            }
        }
    }

    /**
     * 处理远程缓存（Redis和数据库）
     */
    private void processRemoteCache(List<Long> absentLocalCacheMemberIds, Long maxTimestamp, List<PostPublish> outboxEntries) {
        List<Long> absentRedisCacheMemberIds = new ArrayList<>();
        List<Long> existRedisCacheMemberIds = new ArrayList<>();

        // 检查Redis中存在的成员
        checkRedisExistence(absentLocalCacheMemberIds, existRedisCacheMemberIds, absentRedisCacheMemberIds);

        // 处理数据库回源
        processDatabaseSource(absentRedisCacheMemberIds, maxTimestamp, outboxEntries);

        // 处理Redis存在的部分
        processRedisSource(existRedisCacheMemberIds, maxTimestamp, outboxEntries);
    }

    /**
     * 检查Redis中成员存在性
     */
    private void checkRedisExistence(List<Long> absentLocalCacheMemberIds,
                                     List<Long> existRedisCacheMemberIds,
                                     List<Long> absentRedisCacheMemberIds) {
        RedisSerializer<String> serializer = redisService.getKeySerializer();
        List<Object> absentMemberIdsObject = redisService.executePipelined(connection -> {
            for (Long memberId : absentLocalCacheMemberIds) {
                String key = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
                connection.keyCommands().exists(Objects.requireNonNull(serializer.serialize(key)));
            }
            return null;
        });
        checkExist(absentLocalCacheMemberIds, absentMemberIdsObject, existRedisCacheMemberIds, absentRedisCacheMemberIds);
    }

    /**
     * 处理数据库回源
     */
    private void processDatabaseSource(List<Long> absentRedisCacheMemberIds, Long maxTimestamp, List<PostPublish> outboxEntries) {
        if (absentRedisCacheMemberIds.isEmpty()) {
            return;
        }

        try {
            Map<Long, List<PostPublish>> dataBasePosts = databaseService.initOutboxBatch(absentRedisCacheMemberIds);
            for (Map.Entry<Long, List<PostPublish>> postListEntry : dataBasePosts.entrySet()) {
                Long memberId = postListEntry.getKey();
                List<PostPublish> postPublishes = postListEntry.getValue();
                saveToLocalCache(memberId, postPublishes);
                addFilteredPosts(postPublishes, maxTimestamp, outboxEntries);
            }
        } catch (Exception e) {
            log.error("从数据库批量加载发件箱失败，memberIds: {}", absentRedisCacheMemberIds, e);
        }
    }

    /**
     * 处理Redis存在的部分
     */
    private void processRedisSource(List<Long> existRedisCacheMemberIds, Long maxTimestamp, List<PostPublish> outboxEntries) {
        for (Long memberId : existRedisCacheMemberIds) {
            try {
                List<PostPublish> postPublishes = outboxPostFromRedis(memberId);
                saveToLocalCache(memberId, postPublishes);
                addFilteredPosts(postPublishes, maxTimestamp, outboxEntries);
            } catch (Exception e) {
                log.warn("从Redis加载用户{}发件箱失败", memberId, e);
            }
        }
    }

    /**
     * 添加过滤后的帖子到结果列表
     */
    private void addFilteredPosts(List<PostPublish> postPublishes, Long maxTimestamp, List<PostPublish> outboxEntries) {
        postPublishes.stream()
                .filter(postPublish -> postPublish.getCreateTime().getTime() < maxTimestamp)
                .limit(pageSize)
                .forEach(outboxEntries::add);
    }

    /**
     * 从Redis批量获取多个帖子的互动计数器
     */
    private Map<Long, Map<PostInteractionDto.InteractionType, Integer>> postInteractionCounterBatchFromRedis(List<Long> postIds) {
        Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters = new HashMap<>();
        if (postIds == null || postIds.isEmpty()) {
            return counters;
        }

        PartitionResult partition = partitionExistingIds(postIds);
        // 读取已有的 Redis 计数器
        if (!partition.existIds.isEmpty()) {
            loadCountersFromRedis(partition.existIds, counters);
        }
        // 回源缺失部分
        if (!partition.absentIds.isEmpty()) {
            loadMissingCountersFromDb(partition.absentIds, counters);
        }
        return counters;
    }

    private PartitionResult partitionExistingIds(List<Long> postIds) {
        List<Long> existInRedisIds = new ArrayList<>();
        List<Long> absentInRedisIds = new ArrayList<>();
        RedisSerializer<String> keySerializer = redisService.getKeySerializer();

        List<Object> existsResults = redisService.executePipelined(connection -> {
            for (Long postId : postIds) {
                String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                connection.keyCommands().exists(Objects.requireNonNull(keySerializer.serialize(counterKey)));
            }
            return null;
        });

        for (int i = 0; i < postIds.size(); i++) {
            if (existsResults.get(i) instanceof Boolean exists && Boolean.TRUE.equals(exists)) {
                existInRedisIds.add(postIds.get(i));
            } else {
                absentInRedisIds.add(postIds.get(i));
            }
        }
        return new PartitionResult(existInRedisIds, absentInRedisIds);
    }

    private void loadCountersFromRedis(List<Long> existIds,
                                       Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters) {
        if (existIds.isEmpty()) {
            return;
        }
        RedisSerializer<String> keySerializer = redisService.getKeySerializer();
        List<Object> counterResults = redisService.executePipelined(connection -> {
            for (Long postId : existIds) {
                String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                connection.hashCommands().hGetAll(Objects.requireNonNull(keySerializer.serialize(counterKey)));
            }
            return null;
        });

        for (int i = 0; i < existIds.size(); i++) {
            Long postId = existIds.get(i);
            Object counterObj = counterResults.get(i);
            Map<PostInteractionDto.InteractionType, Integer> parsed = parseRedisCounter(counterObj, postId);
            if (parsed != null) {
                counters.put(postId, parsed);
            }
        }
    }

    private void loadMissingCountersFromDb(List<Long> absentIds,
                                           Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters) {
        if (absentIds.isEmpty()) {
            return;
        }
        try {
            counters.putAll(databaseService.initPostCounterBatch(absentIds));
        } catch (Exception e) {
            log.error("从数据库加载计数器失败，postIds: {}", absentIds, e);
            for (Long postId : absentIds) {
                counters.put(postId, emptyCounter());
            }
        }
    }

    private Map<PostInteractionDto.InteractionType, Integer> parseRedisCounter(Object counterObj, Long postId) {
        if (!(counterObj instanceof Map<?, ?> counterMap)) {
            return Collections.emptyMap();
        }
        Map<PostInteractionDto.InteractionType, Integer> counter = new EnumMap<>(PostInteractionDto.InteractionType.class);
        counterMap.forEach((key, value) -> {
            try {
                if (key instanceof String keyStr && value instanceof Integer count) {
                    PostInteractionDto.InteractionType type = PostInteractionDto.InteractionType.valueOf(keyStr);
                    counter.put(type, count);
                }
            } catch (Exception e) {
                log.warn("解析计数器数据失败，postId: {}, key: {}, value: {}", postId, key, value, e);
            }
        });
        return counter;
    }

    private Map<PostInteractionDto.InteractionType, Integer> emptyCounter() {
        Map<PostInteractionDto.InteractionType, Integer> defaultCounter = new EnumMap<>(PostInteractionDto.InteractionType.class);
        for (PostInteractionDto.InteractionType type : PostInteractionDto.InteractionType.values()) {
            defaultCounter.put(type, 0);
        }
        return defaultCounter;
    }


    /**
     * 批量获取多个帖子的互动计数器。
     */
    @Override
    public Map<Long, Map<PostInteractionDto.InteractionType, Integer>> postInteractionCounterBatch(List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters = new HashMap<>();
        List<Long> absentInLocalCacheIds = new ArrayList<>();

        loadFromLocalCache(postIds, counters, absentInLocalCacheIds);

        if (absentInLocalCacheIds.isEmpty()) {
            return counters;
        }

        try {
            Map<Long, Map<PostInteractionDto.InteractionType, Integer>> noneLocalCache =
                    postInteractionCounterBatchFromRedis(absentInLocalCacheIds);
            counters.putAll(noneLocalCache);
            backfillLocalCache(noneLocalCache);
        } catch (Exception e) {
            log.error("批量获取计数器失败，postIds: {}", absentInLocalCacheIds, e);
            fillDefaultCounters(absentInLocalCacheIds, counters);
        }
        return counters;
    }

    private void loadFromLocalCache(List<Long> postIds,
                                    Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters,
                                    List<Long> absentInLocalCacheIds) {
        for (Long postId : postIds) {
            String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
            Object counterObject = JdHotKeyStore.getValue(counterKey);
            if (counterObject instanceof Map<?, ?> map) {
                Map<PostInteractionDto.InteractionType, Integer> counter =
                        new EnumMap<>(PostInteractionDto.InteractionType.class);
                map.forEach((k, v) -> {
                    if (k instanceof PostInteractionDto.InteractionType type && v instanceof Integer count) {
                        counter.put(type, count);
                    }
                });
                counters.put(postId, counter);
            } else {
                absentInLocalCacheIds.add(postId);
            }
        }
    }

    private void backfillLocalCache(Map<Long, Map<PostInteractionDto.InteractionType, Integer>> noneLocalCache) {
        for (Map.Entry<Long, Map<PostInteractionDto.InteractionType, Integer>> entry : noneLocalCache.entrySet()) {
            Long postId = entry.getKey();
            String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
            JdHotKeyStore.smartSet(counterKey, entry.getValue());
        }
    }

    private void fillDefaultCounters(List<Long> postIds,
                                     Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters) {
        for (Long postId : postIds) {
            counters.put(postId, emptyCounter());
        }
    }


    /**
     * 加入已点赞集合
     */
    @Override
    public void addLike(Long memberId, Long postId, Long timestamp) {
        String key = CacheKeyPrefix.POST_LIKE_PREFIX + memberId;
        if (Boolean.FALSE.equals(redisService.hasKey(key))) {
            databaseService.initLikedPost(memberId);
        }
        redisService.zSetAdd(key, postId, timestamp);
    }


    /**
     * Post交互计数器
     */
    @Override
    public void createInteractionCounter(Long memberId, Long postId) {
        Map<String, Long> counterMap = new HashMap<>();
        counterMap.put(PostInteractionDto.InteractionType.VIEW.name(), 0L);
        counterMap.put(PostInteractionDto.InteractionType.LIKE.name(), 0L);
        counterMap.put(PostInteractionDto.InteractionType.COMMENT.name(), 0L);
        counterMap.put(PostInteractionDto.InteractionType.FORWARD.name(), 0L);
        String key = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;

        try {
            redisService.hSetAll(key, counterMap);

            // 增加异常处理，避免热门用户服务不可用时影响核心功能
            doUpdate(memberId, postId, key, counterMap);
        } catch (Exception e) {
            log.error("创建帖子交互计数器失败，postId: {}", postId, e);
            throw e;
        }
    }

    private void doUpdate(Long memberId, Long postId, String key, Map<String, Long> counterMap) {
        try {
            if (followCacheService != null && followCacheService.isHotMember(memberId)) {
                JdHotKeyStore.forceSet(key, counterMap);
                log.debug("为热门用户 {} 的帖子 {} 创建本地缓存计数器", memberId, postId);
            }
        } catch (Exception e) {
            log.warn("判断热门用户状态失败，memberId: {}, postId: {}", memberId, postId, e);
            // 继续执行，不影响主流程
        }
    }


    /**
     * 批量查询点赞状态
     */
    @Override
    public Map<Long, Boolean> likedBatch(Long memberId, List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 布隆过滤器快速查询
        Map<Long, Boolean> likeStatuses = HashMap.newHashMap(postIds.size());
        List<Long> mayLikedIds = new ArrayList<>(postIds.size());
        for (Long postId : postIds) {
            if (!likeFilter.mightContain(memberId, postId)) {
                likeStatuses.put(postId, false);
            } else {
                mayLikedIds.add(postId);
            }
        }
        // redis中不存在用户的点赞post zset，从数据库回源
        String key = CacheKeyPrefix.POST_LIKE_PREFIX + memberId;
        if (Boolean.FALSE.equals(redisService.hasKey(key))) {
            databaseService.initLikedPost(memberId);
        }
        // pipeline判断目标post是否在用户点赞post set
        List<Object> likeStatusesObject = redisService.executePipelined(connection -> {
            RedisSerializer<String> serializer = redisService.getKeySerializer();
            for (Long postId : mayLikedIds) {
                connection.zSetCommands().zScore(
                        Objects.requireNonNull(serializer.serialize(key)),
                        Objects.requireNonNull(serializer.serialize(String.valueOf(postId))));
            }
            return null;
        });
        for (int i = 0; i < mayLikedIds.size(); i++) {
            Long postId = mayLikedIds.get(i);
            Object likeStatusObj = likeStatusesObject.get(i);
            likeStatuses.put(postId, likeStatusObj instanceof Double);
        }
        return likeStatuses;
    }

    private record PartitionResult(List<Long> existIds, List<Long> absentIds) {
    }
}
