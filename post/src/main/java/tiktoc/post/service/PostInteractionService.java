package tiktoc.post.service;

import tiktoc.common.dto.post.PostInteractionDto;

/**
 * 帖子互动服务接口
 * 处理用户对帖子的点赞、评论等互动行为
 */
public interface PostInteractionService {
    /**
     * 发送帖子互动事件
     */
    void sendEvent(PostInteractionDto dto);
}
