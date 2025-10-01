package tiktoc.post.service;

import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;

import java.util.List;
import java.util.Map;

/**
 * post缓存服务
 */
public interface PostCacheService {
    /**
     * 从Redis获得发件箱post集合哈希，用于与本地缓存的发件箱比较
     */
    int outboxPostHashFromRedis(Long memberId);

    /**
     * 从Redis加载用户已发布过的Post内容，用于更新本地缓存的发件箱和查询发件箱时本地无缓存的场景
     */
    List<PostPublish> outboxPostFromRedis(Long memberId);

    /**
     * 获得收件箱中maxTimestamp之前最新PAGE_SIZE条内容
     */
    List<PostPublish> inboxPost(Long memberId, Long maxTimestamp);

    /**
     * 批量查询Post内容
     */
    Map<Long, PostPublish> postPublishBatch(List<Long> postIds);

    /**
     * 从发件箱批量获得post
     */
    List<PostPublish> outboxPostBatch(List<Long> memberIds, Long maxTimestamp);

    /**
     * 批量获取多个帖子的互动计数器。
     */
    Map<Long, Map<PostInteractionDto.InteractionType, Integer>> postInteractionCounterBatch(List<Long> postIds);

    /**
     * 加入已点赞集合
     */
    void addLike(Long memberId, Long postId, Long timestamp);

    /**
     * Post交互计数器
     */
    void createInteractionCounter(Long memberId, Long postId);

    /**
     * 批量查询点赞状态
     */
    Map<Long, Boolean> likedBatch(Long memberId, List<Long> postIds);
}
