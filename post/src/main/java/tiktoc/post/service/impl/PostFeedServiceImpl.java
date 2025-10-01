package tiktoc.post.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.FeedResponse;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.PostView;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostCacheService;
import tiktoc.post.service.PostCounterService;
import tiktoc.post.service.PostFeedService;
import tiktoc.post.service.PostViewService;

import java.util.*;
import java.util.stream.Collectors;

/**
 * post feed流获取接口
 */
@Slf4j
@Service
public class PostFeedServiceImpl implements PostFeedService {
    private final PostViewService postViewService;
    private final RedisService redisService;
    private final PostCounterService postCounterService;
    private final PostCacheService postCacheService;
    @Value("${feed.page-size}")
    private int PAGE_SIZE;
    @DubboReference(
            interfaceClass = FollowCacheService.class,
            version = "1.0.0",
            timeout = 5000,
            check = false,
            retries = 2,
            group = "default"
    )
    private FollowCacheService followCacheService;

    @Autowired
    public PostFeedServiceImpl(RedisService redisService, PostViewService postViewService, PostCounterService postCounterService,
                               PostCacheService postCacheService) {
        this.redisService = redisService;
        this.postViewService = postViewService;
        this.postCounterService = postCounterService;
        this.postCacheService = postCacheService;
    }


    /**
     * 获取用户Feed
     * lastTimestamp用于分页，表示上次获取的最后一条帖子的时间戳
     * 如果lastTimestamp为Long.MAX_VALUE，表示首页加载
     */
    @Override
    public FeedResponse feed(Long viewer, Long lastTimestamp) {
        if (lastTimestamp == Long.MAX_VALUE) {
            updateReadSnapshot(viewer);
        }

        // 修正：排除等于lastTimestamp的帖子，避免重复
        long maxTimestamp = lastTimestamp == Long.MAX_VALUE ? Long.MAX_VALUE : lastTimestamp - 1;

        // 从收件箱获取非大V推送的帖子ID，推模式
        List<PostPublish> postPublishes = postCacheService.inboxPost(viewer, maxTimestamp);

        // 修正：缓存关注的热门用户列表，避免重复查询和过滤
        Set<Long> followingSet = followCacheService.followingSet(viewer);
        List<Long> hotFollowingIds = followingSet.stream()
                .filter(followCacheService::isHotMember)
                .limit(50) // 修正：限制热门用户数量，避免性能问题
                .toList();

        // 从所有关注的热门用户的发件箱中拉取帖子ID，拉模式
        // 修正：限制每个热门用户拉取的帖子数量
        if (!hotFollowingIds.isEmpty()) {
            postPublishes.addAll(postCacheService.outboxPostBatch(hotFollowingIds, maxTimestamp));
        }

        // 修正：添加去重逻辑 - 使用Set根据postId去重
        Map<Long, PostPublish> uniquePosts = new LinkedHashMap<>();
        for (PostPublish post : postPublishes) {
            // 只保留时间戳更大的版本（更新的帖子）
            if (!uniquePosts.containsKey(post.getId()) ||
                    uniquePosts.get(post.getId()).getCreateTime().getTime() < post.getCreateTime().getTime()) {
                uniquePosts.put(post.getId(), post);
            }
        }

        // 修正：改进排序逻辑 - 使用Stream排序，更高效
        List<PostPublish> sortedPosts = uniquePosts.values().stream()
                .sorted((a, b) -> Long.compare(b.getCreateTime().getTime(), a.getCreateTime().getTime()))
                .limit(PAGE_SIZE) // 修正：在排序后立即限制数量
                .toList();

        // 取top PAGE_SIZE个帖子
        Map<Long, PostView> postViewMap = new HashMap<>(sortedPosts.size());
        long nextLastTimestamp = -1L;

        for (PostPublish entry : sortedPosts) {
            postViewMap.put(entry.getId(), PostView.builder()
                    .id(entry.getId())
                    .memberId(entry.getMemberId())
                    .content(entry.getContent())
                    .timestamp(entry.getCreateTime().getTime())
                    .counter(null)
                    .liked(false)
                    .build());
            nextLastTimestamp = entry.getCreateTime().getTime();
        }

        // 根据ID批量获取内容
        if (!postViewMap.isEmpty()) {
            postViewService.fillView(viewer, postViewMap.keySet().stream().toList(), postViewMap);
        }

        // 组装并返回结果
        FeedResponse response = new FeedResponse();
        response.setPosts(postViewMap.values().stream()
                .sorted(Comparator.comparing(PostView::getTimestamp).reversed())
                .toList());
        response.setNextTimestamp(nextLastTimestamp);
        return response;
    }


    public void updateReadSnapshot(Long viewer) {
        // 如果是首页加载，更新用户最新阅读时间戳
        String maxReadTimeKey = CacheKeyPrefix.MEMBER_MAX_READ_TIME + viewer;
        redisService.set(maxReadTimeKey, System.currentTimeMillis());
    }

    /**
     * 未读帖子计数
     */
    @Override
    public Integer unreadCount(Long viewer) {
        // 修正：缓存关注列表，避免重复查询
        Set<Long> followingSet = followCacheService.followingSet(viewer);
        if (followingSet.isEmpty()) {
            return 0;
        }

        // 获取关注列表中热门用户
        Set<Long> hotFollowingIds = followingSet.stream()
                .filter(followCacheService::isHotMember)
                .collect(Collectors.toSet());

        // 获得当前收件箱计数
        int unreadCount = postCounterService.inboxUnreadCount(viewer);
        if (!hotFollowingIds.isEmpty()) {
            unreadCount += postCounterService.hotMemberUnreadCount(hotFollowingIds, viewer);
        }
        // 获得热门用户的未读数

        return unreadCount;
    }
}
