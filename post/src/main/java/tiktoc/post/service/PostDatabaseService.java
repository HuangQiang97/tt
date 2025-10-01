package tiktoc.post.service;

import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;

import java.util.List;
import java.util.Map;

/**
 * post数据库操作
 */
public interface PostDatabaseService {
    /**
     * 从数据库批量加载post内容，并写入Redis
     */
    Map<Long, PostPublish> initPostPublishBatch(List<Long> postIds);

    /**
     * 批量加载用户发件箱
     */
    Map<Long, List<PostPublish>> initOutboxBatch(List<Long> memberIds);

    /**
     * 加载用户发件箱，跟新发布的postId，post内容，以及发件箱hash值
     */
    List<PostPublish> initOutbox(Long memberId);

    /**
     * 加载用户点赞集合
     */
    void initLikedPost(Long memberId);

    /**
     * 批量加载用户互动计数器
     */
    Map<Long, Map<PostInteractionDto.InteractionType, Integer>> initPostCounterBatch(List<Long> postIds);

    /**
     * 更新post互动计数器
     */
    void updatePostCounter(Long postId, PostInteractionDto.InteractionType counterType, int count);

    /**
     * 批量更新post互动计数器
     */
    void updatePostCounterBatch(Map<Long, Integer> counterMap, PostInteractionDto.InteractionType counterType);

    void savePostLike(Long memberId, Long postId);
}
