package tiktoc.post.service;

import tiktoc.common.dto.post.FeedResponse;

/**
 * 获取用户时间线
 */
public interface PostFeedService {
    /**
     * 获取用户的时间线 (Feed)
     */
    FeedResponse feed(Long viewer, Long lastTimestamp);

    /**
     * 获取用户未读的post数量
     */
    Integer unreadCount(Long memberId);
}
