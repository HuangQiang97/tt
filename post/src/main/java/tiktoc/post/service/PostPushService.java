package tiktoc.post.service;

import tiktoc.common.dto.post.PostPublish;

/**
 * 推送非热门用户的新发布post到关注者
 */
public interface PostPushService {
    /**
     * 推送post
     */
    void pushPost(PostPublish event);
}
