package tiktoc.follow.service.impl;


import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.follow.FollowEvent;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.FollowUtil;
import tiktoc.follow.dao.FollowEventProvider;
import tiktoc.follow.service.FollowService;
import tiktoc.follow.service.IdempotencyService;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 关注服务逻辑
 *
 * @author huangqiang 2025/5/18 下午2:53
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class FollowServiceImpl implements FollowService {

    private final FollowCacheService followCacheService;
    private final FollowEventProvider followEventProvider;
    private final IdempotencyService idempotencyService;

    // 关注/取消关注需要添加分布式锁，防止重复操作
    @Value("${redis.expire.idempotency-lock}")
    private long idempotencyLockTimeout;

    @Autowired
    public FollowServiceImpl(FollowCacheService followCacheService,
                             FollowEventProvider followEventProvider,
                             IdempotencyService idempotencyService
    ) {
        this.followCacheService = followCacheService;
        this.followEventProvider = followEventProvider;
        this.idempotencyService = idempotencyService;
    }

    private static List<Long> extractRelation(Object followedMembersObject) {
        if (followedMembersObject instanceof List<?> followedMembersRawList) {
            try {
                return followedMembersRawList.stream()
                        .map(item -> (Long) item)
                        .collect(Collectors.toList());
            } catch (ClassCastException e) {
                log.error("转换列表时发现不匹配的类型: {}", e.getMessage());
            }
        }
        return Collections.emptyList();
    }

    @Override
    public void follow(Long fromId, Long toId) {
        // 幂等键加分布式锁，防止重复操作
        String idempotencyKey = getIdempotencyKey(fromId, toId, FollowEvent.ActionType.FOLLOW);
        boolean locked = idempotencyService.tryAcquireLock(idempotencyKey, idempotencyLockTimeout);
        if (!locked) {
            // 重复请求
            log.warn("Follow operation for key {} was skipped due to idempotency check.", idempotencyKey);
            // 409 Conflict 重复或正在处理
            throw new ApiException(ResultCode.REPLICATE_REQUEST);
        }
        if (followCacheService.isFollowing(fromId, toId)) {
            log.warn("Member {} is already following user {}. Skipping follow operation.", fromId, toId);
            // 409 Conflict 重复或正在处理
            throw new ApiException(ResultCode.REPLICATE_FOLLOW);
        }
        // mq异步
        FollowEvent event = new FollowEvent(fromId, toId, FollowEvent.ActionType.FOLLOW, idempotencyKey, new Date());
        followEventProvider.send(event);
    }

    @Override
    public void unfollow(Long fromId, Long toId) {
        // 幂等键加分布式锁，防止重复操作
        String idempotencyKey = getIdempotencyKey(fromId, toId, FollowEvent.ActionType.UNFOLLOW);
        boolean locked = idempotencyService.tryAcquireLock(idempotencyKey, idempotencyLockTimeout);
        if (!locked) {
            // 重复请求
            log.warn("unFollow operation for key {} was skipped due to idempotency check.", idempotencyKey);
            // 409 Conflict 重复或正在处理
            throw new ApiException(ResultCode.REPLICATE_REQUEST);
        }
        if (!followCacheService.isFollowing(fromId, toId)) {
            log.warn("Member {} is not following user {}. Skipping unfollow operation.", fromId, toId);
            // 409 Conflict 重复或正在处理
            throw new ApiException(ResultCode.REPLICATE_UNFOLLOW);
        }
        // mq异步
        FollowEvent event = new FollowEvent(fromId, toId, FollowEvent.ActionType.UNFOLLOW, idempotencyKey, new Date());
        followEventProvider.send(event);
    }

    @Override
    public Map<Long, Boolean> isFollowingBatch(Long fromId, List<Long> toIds) {
        return followCacheService.isFollowingBatch(fromId, toIds);
    }

    @Override
    public List<Long> following(Long memberId) {
        String hotMemberFollowingKey = CacheKeyPrefix.FOLLOWING_MEMBER_PREFIX + memberId;
        Object followingMembersObject = JdHotKeyStore.getValue(hotMemberFollowingKey);
        if (followingMembersObject == null) {
            List<Long> followingMembers = new ArrayList<>(followCacheService.followingSet(memberId));
            // 给热key赋值value，如果是热key，该方法才会赋值，非热key，什么也不做
            // 只有在新晋热key或者缓存已过期时才赋值，非热key不赋值
            JdHotKeyStore.smartSet(hotMemberFollowingKey, followingMembers);
            return followingMembers;
        }
        log.debug("Cache hit for following list of member: {}", memberId);
        return extractRelation(followingMembersObject);
    }

    @Override
    public List<Long> followed(Long memberId) {

        String hotMemberFollowedKey = CacheKeyPrefix.FOLLOWED_MEMBER_PREFIX + memberId;
        Object followedMembersObject = JdHotKeyStore.getValue(hotMemberFollowedKey);
        if (followedMembersObject == null) {
            List<Long> followedMembers = new ArrayList<>(followCacheService.followedSet(memberId));
            JdHotKeyStore.smartSet(hotMemberFollowedKey, followedMembers);
            return followedMembers;
        }
        log.debug("Cache hit for followed list of member: {}", memberId);
        return extractRelation(followedMembersObject);
    }

    @Override
    public Integer followedCount(Long id) {
        return followCacheService.followedCount(id);
    }

    @Override
    public Integer followingCount(Long id) {
        return followCacheService.followingCount(id);
    }

    /**
     * 生成幂等性键，防止同一个操作并发执行
     * 优先从请求头获取 X-Request-ID，如果没有则生成一个新的UUID
     * 最终的key = "idempotency:" + operationType + ":" + fromId + ":" + toId
     */
    private String getIdempotencyKey(Long fromId, Long toId, FollowEvent.ActionType operationType) {
        return String.format("idempotency:%s:%s", operationType.name(), FollowUtil.buildFollowKey(fromId, toId));
    }

}
