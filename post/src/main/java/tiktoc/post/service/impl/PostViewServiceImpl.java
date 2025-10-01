package tiktoc.post.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.PostView;
import tiktoc.post.dao.PostInteractionProvider;
import tiktoc.post.service.PostCacheService;
import tiktoc.post.service.PostViewService;

import java.util.*;
import java.util.stream.Collectors;

/**
 * post查看展示接口
 */
@Service
@Slf4j
public class PostViewServiceImpl implements PostViewService {
    private final PostInteractionProvider interactionProvider;
    private final PostCacheService cacheService;

    @Autowired
    public PostViewServiceImpl(
            PostInteractionProvider interactionProvider,
            PostCacheService cacheService) {
        this.interactionProvider = interactionProvider;
        this.cacheService = cacheService;
    }

    @Override
    public PostView postView(Long postId, Long memberId) {
        // 内容获取
        return postViewBatch(List.of(postId), memberId).stream().findFirst().orElse(null);
    }

    @Override
    public List<PostView> postViewBatch(List<Long> postIds, Long memberId) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyList();
        }

        try {
            // 获得post展示对象
            Map<Long, PostView> postViews = cacheService.postPublishBatch(postIds).
                    entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> {
                        PostPublish postPublish = entry.getValue();
                        return PostView.builder()
                                .id(postPublish.getId())
                                .memberId(postPublish.getMemberId())
                                .content(postPublish.getContent())
                                .timestamp(postPublish.getCreateTime().getTime())
                                .counter(null)
                                .liked(false)
                                .build();
                    }));

            // 只对成功获取到的帖子进行后续处理
            List<Long> validPostIds = postViews.keySet().stream().toList();
            if (validPostIds.isEmpty()) {
                return Collections.emptyList();
            }

            // 加载计数器和点赞状态
            fillView(memberId, validPostIds, postViews);

            // 异步增加阅读计数器，避免影响查询性能
            try {
                incrReadCount(memberId, validPostIds);
            } catch (Exception e) {
                log.warn("增加阅读计数失败，memberId: {}, postIds: {}", memberId, validPostIds, e);
                // 阅读计数失败不影响主流程
            }

            // 返回按时间降序排列的帖子视图列表
            return postViews.values().stream()
                    .sorted(Comparator.comparing(PostView::getTimestamp).reversed())
                    .toList();
        } catch (Exception e) {
            log.error("批量获取帖子视图失败，postIds: {}, memberId: {}", postIds, memberId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<PostView> postViewHomepage(Long memberId, Long maxTimestamp) {
        try {
            // 获得memberId发件箱 post展示试图
            Map<Long, PostView> postViews = cacheService.outboxPostBatch(List.of(memberId), maxTimestamp)
                    .stream().collect(Collectors.toMap(PostPublish::getId, postPublish -> PostView.builder()
                            .id(postPublish.getId())
                            .memberId(postPublish.getMemberId())
                            .content(postPublish.getContent())
                            .timestamp(postPublish.getCreateTime().getTime())
                            .counter(null)
                            .liked(false)
                            .build()));

            List<Long> postIds = postViews.keySet().stream().toList();
            if (postIds.isEmpty()) {
                return Collections.emptyList();
            }

            //填充post交互计数器和点赞状态
            fillView(memberId, postIds, postViews);

            // 异步增加阅读计数器
            try {
                incrReadCount(memberId, postIds);
            } catch (Exception e) {
                log.warn("增加阅读计数失败，memberId: {}, postIds: {}", memberId, postIds, e);
            }

            return postViews.values().stream()
                    .sorted(Comparator.comparing(PostView::getTimestamp).reversed())
                    .toList();
        } catch (Exception e) {
            log.error("获取用户主页帖子失败，memberId: {}, maxTimestamp: {}", memberId, maxTimestamp, e);
            return Collections.emptyList();
        }
    }

    /**
     * 填充post交互计数器和点赞状态
     */
    public void fillView(Long memberId, List<Long> postIds, Map<Long, PostView> postViews) {
        try {
            // 加载计数器
            Map<Long, Map<PostInteractionDto.InteractionType, Integer>> counters =
                    cacheService.postInteractionCounterBatch(postIds);
            counters.forEach((postId, counter) -> {
                PostView postView = postViews.get(postId);
                if (postView != null) {
                    postView.setCounter(counter);
                }
            });
        } catch (Exception e) {
            log.error("加载帖子计数器失败，postIds: {}", postIds, e);
            // 计数器加载失败，设置默认值
            postViews.values().forEach(postView -> {
                Map<PostInteractionDto.InteractionType, Integer> defaultCounter = new HashMap<>();
                for (PostInteractionDto.InteractionType type : PostInteractionDto.InteractionType.values()) {
                    defaultCounter.put(type, 0);
                }
                postView.setCounter(defaultCounter);
            });
        }

        try {
            // 加载点赞状态
            Map<Long, Boolean> likeStatuses = cacheService.likedBatch(memberId, postIds);
            likeStatuses.forEach((postId, liked) -> {
                PostView postView = postViews.get(postId);
                if (postView != null) {
                    postView.setLiked(liked);
                }
            });
        } catch (Exception e) {
            log.error("加载点赞状态失败，memberId: {}, postIds: {}", memberId, postIds, e);
            // 点赞状态加载失败，默认为未点赞
            postViews.values().forEach(postView -> postView.setLiked(false));
        }
    }

    /**
     * 增加阅读计数
     */
    private void incrReadCount(Long memberId, List<Long> postIds) {
        // 增加阅读计数
        for (Long postId : postIds) {
            PostInteractionDto dto = new PostInteractionDto();
            dto.setType(PostInteractionDto.InteractionType.VIEW);
            dto.setMemberId(memberId);
            dto.setPostId(postId);
            interactionProvider.send(dto);
        }
    }

}
