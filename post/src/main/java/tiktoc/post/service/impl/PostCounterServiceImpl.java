package tiktoc.post.service.impl;


import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Service;
import tiktoc.common.component.MemberFilter;
import tiktoc.common.component.TimeRingCounter;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostCacheService;
import tiktoc.post.service.PostCounterService;
import tiktoc.post.service.PostDatabaseService;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * post互动计数服务
 */
@Slf4j
@Service
public class PostCounterServiceImpl implements PostCounterService {

    // 聚合后累加，定时同步到缓存
    private final TimeRingCounter viewTimeCounter;
    private final TimeRingCounter likeTimeCounter;
    private final TimeRingCounter commentTimeCounter;
    private final TimeRingCounter forwardTimeCounter;
    private final PostCacheService postCacheService;
    private final MemberFilter memberLikeFilter;
    private final RedisService redisService;
    private final PostDatabaseService postDatabaseService;

    @Autowired
    public PostCounterServiceImpl(
            @Qualifier("viewTimeCounter") TimeRingCounter viewTimeCounter,
            @Qualifier("likeTimeCounter") TimeRingCounter likeTimeCounter,
            @Qualifier("commentTimeCounter") TimeRingCounter commentTimeCounter,
            @Qualifier("forwardTimeCounter") TimeRingCounter forwardTimeCounter,
            MemberFilter memberLikeFilter,
            PostCacheService postCacheService,
            RedisService redisService,
            PostDatabaseService postDatabaseService) {
        this.viewTimeCounter = viewTimeCounter;
        this.likeTimeCounter = likeTimeCounter;
        this.commentTimeCounter = commentTimeCounter;
        this.forwardTimeCounter = forwardTimeCounter;
        this.memberLikeFilter = memberLikeFilter;
        this.postCacheService = postCacheService;
        this.redisService = redisService;
        this.postDatabaseService = postDatabaseService;
    }


    @Override
    public int hotMemberUnreadCount(Set<Long> hotFollowingIds, Long viewer) {
        // 当前用户最后一次阅读时间戳
        String key = CacheKeyPrefix.MEMBER_MAX_READ_TIME + viewer;
        Object readTimestampObject = redisService.get(key);
        // 用户未读取过时应该使用0，表示所有内容都是未读的
        long readTimestamp = Objects.isNull(readTimestampObject) ? 0L : (Long) readTimestampObject;
        int count = 0;

        // 查本地缓存
        List<Long> absentHotFollowingIds = new ArrayList<>(hotFollowingIds.size());
        for (Long memberId : hotFollowingIds) {
            String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
            Object outboxObject = JdHotKeyStore.getValue(outboxKey);
            if (Objects.nonNull(outboxObject) && outboxObject instanceof List<?> outboxList) {
                for (Object obj : outboxList) {
                    if (obj instanceof PostPublish post) {
                        if (post.getCreateTime().getTime() > readTimestamp) {
                            count++;
                        }
                    }
                }
            } else {
                absentHotFollowingIds.add(memberId);
            }
        }
        // 本地缓存没有的，从redis中批量获取
        if (absentHotFollowingIds.isEmpty()) {
            return count;
        }
        List<Object> postCounts = redisService.executePipelined(p -> {
            RedisSerializer<String> serializer = redisService.getKeySerializer();
            for (Long memberId : absentHotFollowingIds) {
                String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
                // 获取发布时间大于readTimestamp的帖子数量
                p.zSetCommands().zCount(Objects.requireNonNull(serializer.serialize(outboxKey)), readTimestamp + 1, Double.MAX_VALUE);
            }
            return null;
        });

        // 计数
        for (Object postCount : postCounts) {
            if (postCount instanceof Long cnt) {
                count += cnt;
            }
        }

        return count;
    }

    @Override
    public int inboxUnreadCount(Long viewer) {
        // 当前用户最后一次阅读时间戳
        String readTimeKey = CacheKeyPrefix.MEMBER_MAX_READ_TIME + viewer;
        Object readTimestampObject = redisService.get(readTimeKey);
        // 修正：用户未读取过时应该使用0，表示所有内容都是未读的
        long readTimestamp = Objects.isNull(readTimestampObject) ? 0L : (Long) readTimestampObject;
        // 修正：从用户收件箱中获得发布时间大于readTimestamp的post计数
        String inboxKey = CacheKeyPrefix.MEMBER_POST_INBOX_PREFIX + viewer;
        return (int) redisService.zSetCount(inboxKey, readTimestamp, Double.MAX_VALUE).longValue();
    }

    /**
     * 处理帖子发布事件，创建post交互计数器
     */
    @Override
    public void createPostInteractionCounter(PostPublish event) {
        postCacheService.createInteractionCounter(event.getMemberId(), event.getId());
    }


    @Override
    public void incrViewCount(Long postId) {
        viewTimeCounter.increment(postId);
    }

    @Override
    public void incrLikeCount(Long memberId, Long postId, Long timestamp) {
        // 布隆过滤器+zset前置判断防止重复点赞
        if (checkRepeatLike(memberId, postId)) {
            return;
        }
        postDatabaseService.savePostLike(memberId, postId);

        // 增加点赞记录
        addLike(memberId, postId, timestamp);
        likeTimeCounter.increment(postId);
    }

    @Override
    public void incrCommentCount(Long postId) {
        commentTimeCounter.increment(postId);
    }

    @Override
    public void incrForwardCount(Long postId) {
        forwardTimeCounter.increment(postId);
    }

    /**
     * 重复点赞检查
     */
    private boolean checkRepeatLike(Long memberId, Long postId) {
        return postCacheService.likedBatch(memberId, List.of(postId)).get(postId);
    }

    /**
     * 添加点赞记录
     */
    private void addLike(Long memberId, Long postId, Long timestamp) {
        memberLikeFilter.add(memberId, postId);
        postCacheService.addLike(memberId, postId, timestamp);
    }


}