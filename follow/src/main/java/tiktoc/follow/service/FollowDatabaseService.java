package tiktoc.follow.service;

import tiktoc.mbg.model.UmsFollowed;
import tiktoc.mbg.model.UmsFollowing;

import java.util.List;

/**
 * 关注关系数据库访问服务接口
 * 用于从数据库加载关注关系数据到缓存
 */
public interface FollowDatabaseService {

    /**
     * 从数据库加载用户的关注列表
     */
    List<UmsFollowing> loadFollowing(Long memberId);

    /**
     * 从数据库加载用户的粉丝列表
     */
    List<UmsFollowed> loadFollowed(Long memberId);

    /**
     * 从数据库加载用户的关注数
     */
    Integer loadFollowingCount(Long memberId);

    /**
     * 从数据库加载用户的粉丝数
     */
    Integer loadFollowedCount(Long memberId);

}
