package tiktoc.follow.service.impl;


import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;
import tiktoc.common.util.FollowUtil;
import tiktoc.follow.service.FollowDatabaseService;
import tiktoc.mbg.model.UmsFollowed;
import tiktoc.mbg.model.UmsFollowing;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 关注缓存数据接口
 *
 * @author huangqiang 2025/5/18 下午3:26
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
@DubboService(
        interfaceClass = FollowCacheService.class,
        version = "1.0.0",
        timeout = 5000,
        group = "default"
)
public class FollowCacheServiceImpl implements FollowCacheService {

    private final RedisService redisService;
    private final MemberFilter followFilter;
    private final FollowDatabaseService followDatabaseService;
    // 热门用户查看粉丝时只展示最新FETCH_SIZE个
    @Value("${redis.hot-member.show-size}")
    private int fetchSize = 20;
    // 热门用户粉丝记录分为BUCKET_SIZE个独立数据结构
    @Value("${redis.hot-member.bucket-size}")
    private int bucketSize = 100;
    // 数据库查询空数据时，缓存过期时间，防止缓存穿透
    @Value("${redis.hot-member.empty-follower-expire-seconds}")
    private int emptyCacheExpireSeconds = 5 * 60;

    @Autowired
    public FollowCacheServiceImpl(RedisService redisService, MemberFilter followFilter,
                                  FollowDatabaseService followDatabaseService) {
        this.redisService = redisService;
        this.followFilter = followFilter;
        this.followDatabaseService = followDatabaseService;
    }


    @Override
    public Boolean isFollowing(Long fromId, Long toId) {
        // 布隆过滤器快速判断
        boolean possiblyFollowing = followFilter.mightContain(fromId, toId);
        if (possiblyFollowing) {
            log.info("User {}->{} found in Bloom filter, proceeding to follow (BF false positive or stale).", fromId, toId);
            // 只有可能关注时，才精确检查Redis关注列表
            String followKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + fromId;
            boolean inCache = redisService.hasKey(followKey);

            // 如果缓存中没有该用户的关注列表，从数据库加载
            if (!inCache) {
                log.info("Cache miss for following list of user {}, loading from database", fromId);
                loadFollowingToCache(fromId);
            }
            return redisService.inZSet(followKey, toId);
        }
        return false;
    }

    @Override
    public Map<Long, Boolean> isFollowingBatch(Long from, List<Long> toList) {
        if (toList == null || toList.isEmpty() || from == null) {
            return Collections.emptyMap();
        }
        int n = toList.size();
        Map<Long, Boolean> followState = HashMap.newHashMap(toList.size());
        // 布隆过滤器快速判断
        List<Long> mightFollow = new ArrayList<>(n);
        for (Long toId : toList) {
            if (followFilter.mightContain(from, toId)) {
                mightFollow.add(toId);
            } else {
                followState.put(toId, false);
            }
        }
        if (mightFollow.isEmpty()) {
            return followState;
        }
        // 关注集合中准确查找可能关注的用户
        followState.putAll(loadFollowState(from, mightFollow));
        return followState;
    }

    /**
     * 从关注集合中准确查找可能关注的用户
     */
    private Map<Long, Boolean> loadFollowState(Long from, List<Long> mightFollow) {
        // 检查缓存是否存在，如果不存在则从数据库加载
        String followKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + from;
        if (Boolean.FALSE.equals(redisService.hasKey(followKey))) {
            log.info("Cache miss for following list of user {} in batch check, loading from database", from);
            loadFollowingToCache(from);
        }

        // Pipeline批量判断key是否存在
        RedisSerializer<String> serializer = redisService.getKeySerializer();
        byte[] key = Objects.requireNonNull(serializer.serialize(followKey));
        RedisCallback<Void> callback = connection -> {
            mightFollow.forEach(memberId -> connection.zSetCommands().zScore(key,
                    Objects.requireNonNull(serializer.serialize(String.valueOf(memberId)))));
            return null;
        };
        // 返回值null表示<toList[i],False>,非null表示<toList[i],True>
        List<Object> results = redisService.executePipelined(callback);
        Map<Long, Boolean> followState = HashMap.newHashMap(mightFollow.size());
        for (int i = 0; i < mightFollow.size(); i++) {
            Long memberId = mightFollow.get(i);
            Object score = results.get(i);
            followState.put(memberId, score != null);
        }
        return followState;
    }


    @Override
    public boolean isHotMember(Long memberId) {
        Set<Long> hotMembers = hotMembers();
        return hotMembers.contains(memberId);
    }

    @Override
    public Set<Long> hotMembers() {
        String key = CacheKeyPrefix.HOT_MEMBER_PREFIX;

        Object hotMemberObject = JdHotKeyStore.getValue(key);
        if (hotMemberObject instanceof Set<?> hotMemberSet) {
            return hotMemberSet.stream()
                    .filter(Objects::nonNull)
                    .map(t -> Long.parseLong((String) t))
                    .collect(Collectors.toSet());
        }
        Set<Long> hotMembers = redisService.setMembers(key).stream()
                .filter(Objects::nonNull)
                .map(t -> Long.parseLong((String) t))
                .collect(Collectors.toSet());

        JdHotKeyStore.smartSet(key, hotMembers);

        return hotMembers;
    }

    /**
     * 执行关注/取关
     */
    private void executeFollowOperation(Long fromId, Long toId, boolean isFollow) {
        long score = Instant.now().getEpochSecond();
        RedisSerializer<String> serializer = redisService.getKeySerializer();
        byte[] followingKey = Objects.requireNonNull(serializer.serialize(CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + fromId));
        String rawFollowedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + toId;
        // 如果目标用户是热门用户，则使用分桶存储
        if (isHotMember(toId)) {
            rawFollowedKey = FollowUtil.buildBucketKey(rawFollowedKey, (int) (fromId % bucketSize));
        }
        byte[] followedKey = Objects.requireNonNull(serializer.serialize(rawFollowedKey));
        byte[] toIdKey = Objects.requireNonNull(serializer.serialize(String.valueOf(toId)));
        byte[] fromIdKey = Objects.requireNonNull(serializer.serialize(String.valueOf(fromId)));
        byte[] followedCountKey = Objects.requireNonNull(serializer.serialize(CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + toId));
        byte[] followingCountKey = Objects.requireNonNull(serializer.serialize(CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + fromId));
        // 使用Pipeline批量执行关注/取关操作
        redisService.executePipelined(connection -> {
            updateFollowSet(score, isFollow, connection, followingKey, toIdKey, followedKey, fromIdKey);
            updateCounters(followingCountKey, followedCountKey, connection, isFollow);
            return null;
        });
    }

    /**
     * 更新关注和被关注的ZSet
     */
    private void updateFollowSet(long score, boolean isFollow, RedisConnection connection, byte[] followingKey, byte[] toIdKey, byte[] followedKey, byte[] fromIdKey) {
        if (isFollow) {
            connection.zSetCommands().zAdd(followingKey, score, toIdKey);
            connection.zSetCommands().zAdd(followedKey, score, fromIdKey);
        } else {
            connection.zSetCommands().zRem(followingKey, toIdKey);
            connection.zSetCommands().zRem(followedKey, fromIdKey);
        }
    }

    /**
     * 更新关注和被关注计数
     */
    private void updateCounters(byte[] followingCountKey, byte[] followedCountKey, RedisConnection connection, boolean isFollow) {
        if (isFollow) {
            connection.stringCommands().incr(followingCountKey);
            connection.stringCommands().incr(followedCountKey);
        } else {
            connection.stringCommands().decr(followingCountKey);
            connection.stringCommands().decr(followedCountKey);
        }
    }

    @Override
    public void follow(Long fromId, Long toId) {
        // 确保fromId的关注相关数据都已加载到缓存
        ensureFollowingDataInCache(fromId);

        // 确保toId的被关注相关数据都已加载到缓存
        ensureFollowedDataInCache(toId);

        // 前置判断
        if (Boolean.TRUE.equals(isFollowing(fromId, toId))) {
            return;
        }
        followFilter.add(fromId, toId);
        executeFollowOperation(fromId, toId, true);
    }

    @Override
    public void unFollow(Long fromId, Long toId) {
        // 确保fromId的关注相关数据都已加载到缓存
        ensureFollowingDataInCache(fromId);

        // 确保toId的被关注相关数据都已加载到缓存
        ensureFollowedDataInCache(toId);

        // 前置判断
        if (Boolean.FALSE.equals(isFollowing(fromId, toId))) {
            return;
        }
        executeFollowOperation(fromId, toId, false);
    }

    @Override
    public Set<Long> followingSet(Long id) {
        if (id == null) {
            return Collections.emptySet();
        }

        String followingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + id;
        Object followingObject = JdHotKeyStore.getValue(followingKey);
        if (followingObject instanceof Set<?> followingSet) {
            return followingSet.stream()
                    .filter(Objects::nonNull)
                    .map(value -> Long.parseLong(String.valueOf(value)))
                    .filter(memberId -> memberId > 0) // 过滤掉空标记(-1)
                    .collect(Collectors.toSet());
        }
        ensureFollowingDataInCache(id);

        // 从ZSet中获取所有关注的用户ID
        Set<Object> followingWithScores = redisService.zSetMembers(followingKey);

        Set<Long> followingSet = followingWithScores.stream()
                .filter(Objects::nonNull)
                .map(value -> Long.parseLong(String.valueOf(value)))
                .filter(memberId -> memberId > 0) // 过滤掉空标记(-1)
                .collect(Collectors.toSet());
        JdHotKeyStore.smartSet(followingKey, followingSet);
        return followingSet;
    }

    @Override
    public Set<Long> followedSet(Long id) {
        if (id == null) {
            return Collections.emptySet();
        }

        String followedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + id;
        Object followedObject = JdHotKeyStore.getValue(followedKey);
        if (followedObject instanceof Set<?> followedSet) {
            return followedSet.stream()
                    .filter(Objects::nonNull)
                    .map(value -> Long.parseLong(String.valueOf(value)))
                    .filter(memberId -> memberId > 0) // 过滤掉空标记(-1)
                    .collect(Collectors.toSet());
        }

        // 检查缓存是否存在，不存在则从数据库加载
        ensureFollowedDataInCache(id);
        Set<Long> followers;

        if (isHotMember(id)) {
            // 热门用户需要从所有分片中收集数据
            List<ZSetMember> allFollowers = new ArrayList<>();
            String baseKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + id;
            for (int i = 0; i < bucketSize; i++) {
                String shardKey = FollowUtil.buildBucketKey(baseKey, i);
                List<ZSetMember> shardFollowers = redisService.zSetRangeByScoreDesc(shardKey, Double.MIN_VALUE, Double.MAX_VALUE, fetchSize);
                allFollowers.addAll(shardFollowers);
            }
            // 按时间戳排序并取最新的FETCH_SIZE个
            followers = allFollowers.stream().
                    sorted((a, b) -> Double.compare(b.getScore(), a.getScore())).
                    map(ZSetMember::getValue).limit(fetchSize).collect(Collectors.toSet());
            JdHotKeyStore.smartSet(followedKey, followers);
        } else {
            // 普通用户从单个key获取
            Set<Object> followedWithScores = redisService.zSetMembers(followedKey);

            followers = followedWithScores.stream()
                    .filter(Objects::nonNull)
                    .map(value -> Long.parseLong(String.valueOf(value)))
                    .filter(memberId -> memberId > 0) // 过滤掉空标记(-1)
                    .collect(Collectors.toSet());
        }

        return followers;
    }

    /**
     * 确保用户的关注相关数据都已加载到缓存
     * 包括关注列表和关注数
     */
    private void ensureFollowingDataInCache(Long memberId) {
        String followingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + memberId;
        String followingCountKey = CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + memberId;

        // 检查关注列表是否存在，不存在则加载
        if (Boolean.FALSE.equals(redisService.hasKey(followingKey)) || Boolean.FALSE.equals(redisService.hasKey(followingCountKey))) {
            log.info("Cache miss for following data of user {}, loading from database", memberId);
            loadFollowingToCache(memberId);
        }
    }

    /**
     * 确保用户的被关注相关数据都已加载到缓存
     * 包括被关注列表和被关注数
     */
    private void ensureFollowedDataInCache(Long memberId) {
        String followedCountKey = CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + memberId;

        // 对于热门用户，检查分片数据是否存在
        if (isHotMember(memberId)) {
            boolean anyShardExists = false;
            String baseKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;

            // 检查是否有任何分片存在
            for (int i = 0; i < bucketSize && !anyShardExists; i++) {
                String shardKey = FollowUtil.buildBucketKey(baseKey, i);
                if (Boolean.TRUE.equals(redisService.hasKey(shardKey))) {
                    anyShardExists = true;
                }
            }

            if (!anyShardExists || Boolean.FALSE.equals(redisService.hasKey(followedCountKey))) {
                log.info("Cache miss for hot member {} followed data, loading from database", memberId);
                loadFollowedToCache(memberId);
            }
        } else {
            // 普通用户检查单个key
            String followedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;

            if (Boolean.FALSE.equals(redisService.hasKey(followedKey)) || Boolean.FALSE.equals(redisService.hasKey(followedCountKey))) {
                log.info("Cache miss for followed data of user {}, loading from database", memberId);
                loadFollowedToCache(memberId);
            }
        }
    }

    @Override
    public Integer followedCount(Long memberId) {
        String key = CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + memberId;

        Object countObject = JdHotKeyStore.getValue(key);
        if (countObject instanceof Integer count) {
            return count;
        }

        if (Boolean.FALSE.equals(redisService.hasKey(key))) {
            log.info("Followed count cache miss for user {}, loading from database", memberId);
            loadFollowedToCache(memberId);
        }
        Object value = redisService.get(key);
        int count = value != null ? Integer.parseInt(String.valueOf(value)) : 0;
        JdHotKeyStore.smartSet(key, count);
        return count;
    }

    @Override
    public Integer followingCount(Long memberId) {
        String key = CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + memberId;
        Object countObject = JdHotKeyStore.getValue(key);
        if (countObject instanceof Integer count) {
            return count;
        }
        if (Boolean.FALSE.equals(redisService.hasKey(key))) {
            log.info("Following count cache miss for user {}, loading from database", memberId);
            loadFollowingToCache(memberId);
        }
        Object value = redisService.get(key);
        int count = value != null ? Integer.parseInt(String.valueOf(value)) : 0;
        JdHotKeyStore.smartSet(key, count);
        return count;
    }

    /**
     * 从数据库加载用户的关注列表到缓存
     * 同时确保关注数也被正确设置
     *
     * @param memberId 用户ID
     */
    public void loadFollowingToCache(Long memberId) {
        try {
            // 从数据库加载数据
            List<UmsFollowing> followingList = followDatabaseService.loadFollowing(memberId);

            // 原子性地更新关注列表和关注数
            updateFollowingCache(memberId, followingList);

            log.info("Successfully loaded following cache for user {}, total following: {}.",
                    memberId, followingList.size());

        } catch (Exception e) {
            log.error("Failed to load following list for user {} to cache.", memberId, e);
            // 设置默认值防止重复查询
            setDefaultFollowingCache(memberId);
        }
    }

    /**
     * 原子性地更新关注列表和关注数缓存
     */
    private void updateFollowingCache(Long memberId, List<UmsFollowing> followingList) {
        String followingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + memberId;
        String countKey = CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + memberId;

        redisService.executePipelined(connection -> {
            RedisSerializer<String> serializer = redisService.getKeySerializer();
            byte[] followingKeyBytes = Objects.requireNonNull(serializer.serialize(followingKey));
            byte[] countKeyBytes = Objects.requireNonNull(serializer.serialize(countKey));

            // 先清除旧数据
            connection.keyCommands().del(followingKeyBytes);

            // 设置关注数
            connection.stringCommands().set(countKeyBytes, String.valueOf(followingList.size()).getBytes());

            if (followingList.isEmpty()) {
                // 创建空标记
                connection.zSetCommands().zAdd(followingKeyBytes, 0, "-1".getBytes());
                connection.zSetCommands().zRem(followingKeyBytes, "-1".getBytes());
                connection.commands().expire(followingKeyBytes, emptyCacheExpireSeconds);
            } else {
                // 添加关注数据
                for (UmsFollowing following : followingList) {
                    long toId = FollowUtil.extractMember1(following.getId());
                    byte[] value = Objects.requireNonNull(serializer.serialize(String.valueOf(toId)));
                    connection.zSetCommands().zAdd(followingKeyBytes, following.getUpdateTime().getTime(), value);
                }
            }
            return null;
        });
    }

    /**
     * 设置默认的关注缓存（在数据库查询失败时使用）
     */
    private void setDefaultFollowingCache(Long memberId) {
        String followingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + memberId;
        String countKey = CacheKeyPrefix.MEMBER_FOLLOWING_COUNT_PREFIX + memberId;

        redisService.set(countKey, 0);
        redisService.zSetAdd(followingKey, "-1", 0);
        redisService.zSetRemove(followingKey, "-1");
        redisService.expire(followingKey, emptyCacheExpireSeconds);
    }

    /**
     * 从数据库加载用户的粉丝列表到缓存
     * 同时确保被关注数也被正确设置
     */
    public void loadFollowedToCache(Long memberId) {
        try {
            // 从数据库加载数据
            List<UmsFollowed> followers = followDatabaseService.loadFollowed(memberId);

            // 原子性地更新被关注列表和被关注数
            updateFollowedCache(memberId, followers);

            log.info("Successfully loaded followed cache for user {}, total followers: {}.",
                    memberId, followers.size());

        } catch (Exception e) {
            log.error("Failed to load followers list for user {} to cache.", memberId, e);
            // 设置默认值防止重复查询
            setDefaultFollowedCache(memberId);
        }
    }

    /**
     * 原子性地更新被关注列表和被关注数缓存
     */
    private void updateFollowedCache(Long memberId, List<UmsFollowed> followers) {
        String countKey = CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + memberId;

        if (isHotMember(memberId)) {
            updateHotMemberFollowedCache(memberId, followers, countKey);
        } else {
            updateNormalMemberFollowedCache(memberId, followers, countKey);
        }
    }

    /**
     * 更新普通用户的被关注缓存
     */
    private void updateNormalMemberFollowedCache(Long memberId, List<UmsFollowed> followers, String countKey) {
        String followedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;

        redisService.executePipelined(connection -> {
            RedisSerializer<String> serializer = redisService.getKeySerializer();
            byte[] followedKeyBytes = Objects.requireNonNull(serializer.serialize(followedKey));
            byte[] countKeyBytes = Objects.requireNonNull(serializer.serialize(countKey));

            // 先清除旧数据
            connection.keyCommands().del(followedKeyBytes);

            // 设置被关注数
            connection.stringCommands().set(countKeyBytes, String.valueOf(followers.size()).getBytes());

            if (followers.isEmpty()) {
                // 创建空标记
                connection.zSetCommands().zAdd(followedKeyBytes, 0, "-1".getBytes());
                connection.zSetCommands().zRem(followedKeyBytes, "-1".getBytes());
                connection.commands().expire(followedKeyBytes, emptyCacheExpireSeconds);
            } else {
                // 添加被关注数据
                for (UmsFollowed follower : followers) {
                    long fromId = FollowUtil.extractMember1(follower.getId());
                    byte[] value = Objects.requireNonNull(serializer.serialize(String.valueOf(fromId)));
                    connection.zSetCommands().zAdd(followedKeyBytes, follower.getUpdateTime().getTime(), value);
                }
            }
            return null;
        });
    }

    /**
     * 更新热门用户的被关注缓存（分片处理）
     */
    private void updateHotMemberFollowedCache(Long memberId, List<UmsFollowed> followers, String countKey) {
        String baseKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;

        redisService.executePipelined(connection -> {
            RedisSerializer<String> serializer = redisService.getKeySerializer();
            byte[] countKeyBytes = Objects.requireNonNull(serializer.serialize(countKey));

            // 先清除所有分片的旧数据
            for (int i = 0; i < bucketSize; i++) {
                String shardKey = FollowUtil.buildBucketKey(baseKey, i);
                byte[] shardKeyBytes = Objects.requireNonNull(serializer.serialize(shardKey));
                connection.keyCommands().del(shardKeyBytes);
            }

            // 设置被关注数
            connection.stringCommands().set(countKeyBytes, String.valueOf(followers.size()).getBytes());

            if (followers.isEmpty()) {
                // 为所有分片创建空标记
                for (int i = 0; i < bucketSize; i++) {
                    String shardKey = FollowUtil.buildBucketKey(baseKey, i);
                    byte[] shardKeyBytes = Objects.requireNonNull(serializer.serialize(shardKey));
                    connection.zSetCommands().zAdd(shardKeyBytes, 0, "-1".getBytes());
                    connection.zSetCommands().zRem(shardKeyBytes, "-1".getBytes());
                    connection.commands().expire(shardKeyBytes, emptyCacheExpireSeconds);
                }
            } else {
                // 将被关注数据分散到各个分片
                for (UmsFollowed follower : followers) {
                    long fromId = FollowUtil.extractMember1(follower.getId());
                    String shardKey = FollowUtil.buildBucketKey(baseKey, (int) (fromId % bucketSize));
                    byte[] shardKeyBytes = Objects.requireNonNull(serializer.serialize(shardKey));
                    byte[] value = Objects.requireNonNull(serializer.serialize(String.valueOf(fromId)));
                    connection.zSetCommands().zAdd(shardKeyBytes, follower.getUpdateTime().getTime(), value);
                }
            }
            return null;
        });
    }

    /**
     * 设置默认的被关注缓存（在数据库查询失败时使用）
     */
    private void setDefaultFollowedCache(Long memberId) {
        String countKey = CacheKeyPrefix.MEMBER_FOLLOWED_COUNT_PREFIX + memberId;
        redisService.set(countKey, 0);

        if (isHotMember(memberId)) {
            String baseKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;
            for (int i = 0; i < bucketSize; i++) {
                String shardKey = FollowUtil.buildBucketKey(baseKey, i);
                redisService.zSetAdd(shardKey, "-1", 0);
                redisService.zSetRemove(shardKey, "-1");
                redisService.expire(shardKey, emptyCacheExpireSeconds);
            }
        } else {
            String followedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;
            redisService.zSetAdd(followedKey, "-1", 0);
            redisService.zSetRemove(followedKey, "-1");
            redisService.expire(followedKey, emptyCacheExpireSeconds);
        }
    }
}

