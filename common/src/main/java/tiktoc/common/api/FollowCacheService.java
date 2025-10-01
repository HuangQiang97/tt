package tiktoc.common.api;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 关注缓存数据接口
 */
public interface FollowCacheService {
    /**
     * 判断 from 是否关注 to
     *
     * @param from 发起查询的用户ID
     * @param to   被关注用户ID
     * @return true 关注; false 未关注或数据不存在
     */
    Boolean isFollowing(Long from, Long to);

    /**
     * 批量判断 from 对一组用户的关注关系
     *
     * @param from 发起查询的用户ID
     * @param to   目标用户ID列表
     */
    Map<Long, Boolean> isFollowingBatch(Long from, List<Long> to);

    /**
     * 判定用户是否为热门账号
     *
     * @param id 用户ID
     * @return true 是热门; false 不是
     */
    boolean isHotMember(Long id);

    /**
     * 获取当前缓存中的热门账号集合
     *
     * @return 热门用户ID集合
     */
    Set<Long> hotMembers();

    /**
     * 执行关注操作
     *
     * @param from 主动关注方
     * @param toId 被关注方
     */
    void follow(Long from, Long toId);

    /**
     * 取消关注
     *
     * @param from 主动取关方
     * @param toId 被取关方
     */
    void unFollow(Long from, Long toId);

    /**
     * 获取用户正在关注的用户ID集合
     *
     * @param id 用户ID
     * @return 关注列表
     */
    Set<Long> followingSet(Long id);

    /**
     * 获取关注该用户的粉丝ID集合
     *
     * @param id 用户ID
     * @return 粉丝列表
     */
    Set<Long> followedSet(Long id);

    /**
     * 获取粉丝数量
     *
     * @param id 用户ID
     * @return 粉丝数
     */
    Integer followedCount(Long id);

    /**
     * 获取关注数量
     *
     * @param id 用户ID
     * @return 关注数
     */
    Integer followingCount(Long id);
}
