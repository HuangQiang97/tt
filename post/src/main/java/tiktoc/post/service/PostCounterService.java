package tiktoc.post.service;

import tiktoc.common.dto.post.PostPublish;

import java.util.Set;

/**
 * post互动计数服务
 */
public interface PostCounterService {
    /**
     * 获取用户关注的热门用户发布post的未读互动计数
     */
    int hotMemberUnreadCount(Set<Long> hotFollowingIds, Long viewer);

    /**
     * 获取用户收件箱post的未读互动计数
     */
    int inboxUnreadCount(Long viewer);

    /**
     * 创建post互动计数器
     */
    void createPostInteractionCounter(PostPublish event);

    /**
     * 增加post阅读计数
     */
    void incrViewCount(Long postId);

    /**
     * 增加post点赞计数
     */
    void incrLikeCount(Long memberId, Long postId, Long timestamp);

    /**
     * 增加post评论计数
     */
    void incrCommentCount(Long postId);

    /**
     * 增加post转发计数
     */
    void incrForwardCount(Long postId);
}
