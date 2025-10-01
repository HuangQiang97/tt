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
import java.util.stream.Collectors;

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
    private int PAGE_SIZE;

    @Autowired
    public PostCacheServiceImpl(RedisService redisService, PostDatabaseService databaseService, MemberFilter likeFilter) {
        this.redisService = redisService;
        this.databaseService = databaseService;
        this.likeFilter = likeFilter;

    }

    private static void checkExist(List<Long> absentLocalCacheMemberIds, List<Object> absentMemberIdsObject, List<Long> existRedisCacheMemberIds, List<Long> absentRedisCacheMemberIds) {
        for (int i = 0; i < absentLocalCacheMemberIds.size(); i++) {
            Long memberId = absentLocalCacheMemberIds.get(i);
            if (absentMemberIdsObject.get(i) instanceof Boolean exists && exists) {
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
        if (!redisService.hasKey(outboxHashKey)) {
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
        if (redisService.hasKey(outboxKey)) {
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
                        .collect(Collectors.toList()))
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
        // 修正：使用开区间，排除等于maxTimestamp的帖子
        List<ZSetMember> inboxIds = redisService.zSetRangeByScoreDesc(inboxKey, 0,
                maxTimestamp == Long.MAX_VALUE ? maxTimestamp : maxTimestamp - 0.1, PAGE_SIZE);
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
        Map<Long, PostPublish> postPublishes = new HashMap<>(postIds.size());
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
        // 尝试本地获取
        List<Long> absentLocalCacheMemberIds = new ArrayList<>();
        for (Long memberId : memberIds) {
            String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
            Object outboxObject = JdHotKeyStore.getValue(outboxKey);
            // local cache中降序排列，只取timestamp前最大的PAGE_SIZE个
            int readCount = 0;
            if (outboxObject instanceof List<?> outboxList) {
                for (Object item : outboxList) {
                    if (readCount >= PAGE_SIZE) { // 修正：使用>=而不是>
                        break;
                    }
                    // 修正：排除等于maxTimestamp的帖子
                    if (item instanceof PostPublish postPublish &&
                            postPublish.getCreateTime().getTime() < maxTimestamp) {
                        outboxEntries.add(postPublish);
                        readCount++;
                    }
                }
            } else {
                absentLocalCacheMemberIds.add(memberId);
            }
        }
        if (absentLocalCacheMemberIds.isEmpty()) {
            return outboxEntries;
        }

        // 尝试从redis获取
        // 找到redis中缺失成员
        List<Long> absentRedisCacheMemberIds = new ArrayList<>();
        List<Long> existRedisCacheMemberIds = new ArrayList<>();

        RedisSerializer<String> serializer = redisService.getKeySerializer();
        List<Object> absentMemberIdsObject = redisService.executePipelined(connection -> {
            for (Long memberId : absentLocalCacheMemberIds) {
                String key = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
                connection.keyCommands().exists(Objects.requireNonNull(serializer.serialize(key)));
            }
            return null;
        });
        checkExist(absentLocalCacheMemberIds, absentMemberIdsObject, existRedisCacheMemberIds, absentRedisCacheMemberIds);

        // 从数据库回源，每个用户获取maxTimestamp前PAGE_SIZE条数据
        if (!absentRedisCacheMemberIds.isEmpty()) {
            try { // 修正：添加异常处理
                Map<Long, List<PostPublish>> dataBasePosts = databaseService.initOutboxBatch(absentRedisCacheMemberIds);
                for (Map.Entry<Long, List<PostPublish>> postListEntry : dataBasePosts.entrySet()) {
                    Long memberId = postListEntry.getKey();
                    List<PostPublish> postPublishes = postListEntry.getValue();
                    // 发件箱加入本地缓存
                    saveToLocalCache(memberId, postPublishes);
                    // 每个用户取出maxTimestamp前PAGE_SIZE条数据
                    postPublishes.stream()
                            .filter(postPublish -> postPublish.getCreateTime().getTime() < maxTimestamp)
                            .limit(PAGE_SIZE)
                            .forEach(outboxEntries::add);
                }
            } catch (Exception e) {
                log.error("从数据库批量加载发件箱失败，memberIds: {}", absentRedisCacheMemberIds, e);
                // 继续处理Redis中存在的部分
            }
        }

        // 从redis获取存在部分
        for (Long memberId : existRedisCacheMemberIds) {
            try { // 修正：添加异常处理
                List<PostPublish> postPublishes = outboxPostFromRedis(memberId);
                saveToLocalCache(memberId, postPublishes);
                // 每个用户取出maxTimestamp前PAGE_SIZE条数据
                postPublishes.stream()
                        .filter(postPublish -> postPublish.getCreateTime().getTime() < maxTimestamp)
                        .limit(PAGE_SIZE)
                        .forEach(outboxEntries::add);
            } catch (Exception e) {
                log.warn("从Redis加载用户{}发件箱失败", memberId, e);
                // 继续处理其他用户
            }
        }
        return outboxEntries;
    }

    /**
     * 从Redis批量获取多个帖子的互动计数器
     */
    private Map<Long, Map<PostInteractionDto.InteractionType, Integer>> postInteractionCounterBatchFromRedis(List<Long> postIds) {
        Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters = new HashMap<>();

        // 找到redis中不存在数据的帖子ID
        List<Long> absentInRedisIds = new ArrayList<>();
        List<Long> existInRedisIds = new ArrayList<>();
        RedisSerializer<String> keySerializer = redisService.getKeySerializer();

        List<Object> existsResults = redisService.executePipelined(connection -> {
            for (Long postId : postIds) {
                String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                connection.keyCommands().exists(Objects.requireNonNull(keySerializer.serialize(counterKey)));
            }
            return null;
        });

        for (int i = 0; i < postIds.size(); i++) {
            if (existsResults.get(i) instanceof Boolean exists && exists) {
                existInRedisIds.add(postIds.get(i));
            } else {
                absentInRedisIds.add(postIds.get(i));
            }
        }

        // 从Redis获取存在的计数器数据
        if (!existInRedisIds.isEmpty()) {
            List<Object> counterResults = redisService.executePipelined(connection -> {
                for (Long postId : existInRedisIds) {
                    String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                    connection.hashCommands().hGetAll(Objects.requireNonNull(keySerializer.serialize(counterKey)));
                }
                return null;
            });

            for (int i = 0; i < existInRedisIds.size(); i++) {
                Long postId = existInRedisIds.get(i);
                Object counterObj = counterResults.get(i);
                if (counterObj instanceof Map<?, ?> counterMap) {
                    Map<PostInteractionDto.InteractionType, Integer> counter = new HashMap<>();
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
                    counters.put(postId, counter);
                }
            }
        }

        // 批量从数据库回源缺失的数据到Redis
        if (!absentInRedisIds.isEmpty()) {
            try {
                counters.putAll(databaseService.initPostCounterBatch(absentInRedisIds));
            } catch (Exception e) {
                log.error("从数据库加载计数器失败，postIds: {}", absentInRedisIds, e);
                // 为失败的帖子设置默认计数器
                for (Long postId : absentInRedisIds) {
                    Map<PostInteractionDto.InteractionType, Integer> defaultCounter = new HashMap<>();
                    for (PostInteractionDto.InteractionType type : PostInteractionDto.InteractionType.values()) {
                        defaultCounter.put(type, 0);
                    }
                    counters.put(postId, defaultCounter);
                }
            }
        }

        return counters;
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

        // 尝试从本地缓存批量获取
        for (Long postId : postIds) {
            String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
            Object counterObject = JdHotKeyStore.getValue(counterKey);
            if (counterObject instanceof Map<?, ?> map) {
                Map<PostInteractionDto.InteractionType, Integer> counter = new HashMap<>();
                map.forEach((key, value) -> {
                    if (key instanceof PostInteractionDto.InteractionType type && value instanceof Integer count) {
                        counter.put(type, count);
                    }
                });
                counters.put(postId, counter);
            } else {
                absentInLocalCacheIds.add(postId);
            }
        }

        // 如果本地缓存全部命中，则直接返回
        if (absentInLocalCacheIds.isEmpty()) {
            return counters;
        }

        try {
            Map<Long, Map<PostInteractionDto.InteractionType, Integer>> noneLocalCache = postInteractionCounterBatchFromRedis(absentInLocalCacheIds);
            counters.putAll(noneLocalCache);

            // 回填到本地缓存
            for (Map.Entry<Long, Map<PostInteractionDto.InteractionType, Integer>> entry : noneLocalCache.entrySet()) {
                Long postId = entry.getKey();
                Map<PostInteractionDto.InteractionType, Integer> counter = entry.getValue();
                String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                JdHotKeyStore.smartSet(counterKey, counter);
            }
        } catch (Exception e) {
            log.error("批量获取计数器失败，postIds: {}", absentInLocalCacheIds, e);
            // 为失败的帖子设置默认计数器
            for (Long postId : absentInLocalCacheIds) {
                Map<PostInteractionDto.InteractionType, Integer> defaultCounter = new HashMap<>();
                for (PostInteractionDto.InteractionType type : PostInteractionDto.InteractionType.values()) {
                    defaultCounter.put(type, 0);
                }
                counters.put(postId, defaultCounter);
            }
        }

        return counters;
    }

    /**
     * 加入已点赞集合
     */
    @Override
    public void addLike(Long memberId, Long postId, Long timestamp) {
        String key = CacheKeyPrefix.POST_LIKE_PREFIX + memberId;
        if (!redisService.hasKey(key)) {
            databaseService.initLikedPost(memberId);
        }
        redisService.zSetAdd(key, postId, timestamp);
    }


    /**
     * Post交互计数器 - 修正：改进热门用户判断和缓存策略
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

            // 修正：增加异常处理，避免热门用户服务不可用时影响核心功能
            try {
                if (followCacheService != null && followCacheService.isHotMember(memberId)) {
                    JdHotKeyStore.forceSet(key, counterMap);
                    log.debug("为热门用户 {} 的帖子 {} 创建本地缓存计数器", memberId, postId);
                }
            } catch (Exception e) {
                log.warn("判断热门用户状态失败，memberId: {}, postId: {}", memberId, postId, e);
                // 继续执行，不影响主流程
            }
        } catch (Exception e) {
            log.error("创建帖子交互计数器失败，postId: {}", postId, e);
            throw e;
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
        Map<Long, Boolean> likeStatuses = new HashMap<>(postIds.size());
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
        if (!redisService.hasKey(key)) {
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
            if (likeStatusObj instanceof Double) {
                likeStatuses.put(postId, true);
            } else {
                likeStatuses.put(postId, false);
            }
        }
        return likeStatuses;
    }

}
