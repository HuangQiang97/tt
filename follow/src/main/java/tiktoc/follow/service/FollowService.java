package tiktoc.follow.service;

import java.util.List;
import java.util.Map;

/**
 * @author huangqiang 2025/5/18 下午12:41
 * @version 1.0
 * @since 1.0
 */
public interface FollowService {

    /**
     * 用户 actorId 关注用户 targetId
     */
    void follow(Long actorId, Long targetId);

    /**
     * 用户 actorId 取消关注用户 targetId
     */
    void unfollow(Long actorId, Long targetId);


    /**
     * 批量检查用户 actorId 是否关注了多个用户 toIds
     */
    Map<Long, Boolean> isFollowingBatch(Long fromId, List<Long> toIds);

    /**
     * 获取用户的关注者列表
     */
    List<Long> following(Long id);

    /**
     * 获取用户的被关注列表
     */
    List<Long> followed(Long id);

    /**
     * 获取用户的关注者数量
     */
    Integer followedCount(Long id);

    /**
     * 获取用户的关注数量
     */
    Integer followingCount(Long id);
}