package tiktoc.post.service;

import tiktoc.common.dto.post.PostPublish;

/**
 * 发布帖子服务接口
 */
public interface PostPublishService {
    /**
     * 发布帖子
     */
    long publish(PostPublish dto);
}
