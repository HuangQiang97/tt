package tiktoc.post.service;

import tiktoc.common.dto.post.PostView;

import java.util.List;
import java.util.Map;

/**
 * 帖子查看服务接口
 */
public interface PostViewService {
    /**
     * 获取用户的帖子详情
     */
    PostView postView(Long postId, Long memberId);

    /**
     * 批量获取用户的帖子详情
     */
    List<PostView> postViewBatch(List<Long> postIds, Long memberId);

    /**
     * 查看个人发布列表
     */
    List<PostView> postViewHomepage(Long memberId, Long maxTimestamp);

    /**
     * 增加post互动计数器和是否点赞状态
     */
    void fillView(Long memberId, List<Long> postIds, Map<Long, PostView> postViews);
}
