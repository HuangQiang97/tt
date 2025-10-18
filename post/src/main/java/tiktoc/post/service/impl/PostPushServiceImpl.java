package tiktoc.post.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import tiktoc.common.api.FollowCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.post.service.PostPushService;

import java.util.Set;

/**
 * 推送非热门用户的新发布post到关注者
 */
@Slf4j
@Service
public class PostPushServiceImpl implements PostPushService {
    private final RedisService redisService;
    private final ThreadPoolTaskExecutor postPushExecutor;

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
    public PostPushServiceImpl(RedisService redisService, @Qualifier("postPushExecutor") ThreadPoolTaskExecutor postPushExecutor) {
        this.redisService = redisService;
        this.postPushExecutor = postPushExecutor;
    }

    @Override
    public void pushPost(PostPublish event) {
        Long memberId = event.getMemberId();
        Long postId = event.getId();

        boolean hotMember = followCacheService.isHotMember(memberId);
        // 如果是热门用户，则不推送
        if (hotMember) {
            return;
        }
        pushPostToMember(memberId, postId, event.getCreateTime().getTime());
    }

    /**
     * 异步地将帖子推送给作者的所有粉丝。
     */
    private void pushPostToMember(Long memberId, Long postId, long score) {
        // 在Kafka中，单条消息的处理时间超过了max.poll.interval.ms（默认5分钟），
        // Broker认为这个消费者“已死”或“假死”，从而触发消费者组的re-balance。
        // re-balance，并且当前这条未被ACK的消息会被重新分配给另一个消费者，导致重复处理。
        // 线程池解耦异步时，Consumer Thread几乎不阻塞，立即返回。
        // 线程池CallerRunsPolicy：会让提交任务的线程自己来同步执行这个任务。
        // 反压策略：业务线程池处理不过来 -> 新任务由消费者线程执行 -> 消费者线程被阻塞 -> 从MQ拉取消息的速度减慢 -> MQ中的消息开始堆积 -> 压力被传导回上游MQ
        try {
            Set<Long> followedMembers = followCacheService.followedSet(memberId);
            if (followedMembers.isEmpty()) {
                return;
            }
            postPushExecutor.execute(() -> {
                // 将多次网络请求打包成一次发送给Redis
                RedisCallback<Void> callback = connection -> {
                    for (Long followed : followedMembers) {
                        String inboxKey = CacheKeyPrefix.MEMBER_POST_INBOX_PREFIX + followed;
                        connection.zSetCommands().zAdd(inboxKey.getBytes(), score, postId.toString().getBytes());
                    }
                    return null;
                };
                redisService.executePipelined(callback);
            });

        } catch (Exception e) {
            log.error("Failed to push post {} to fans of member {}", postId, memberId, e);
            throw new ApiException(ResultCode.PUSH_POST_FAILED);
        }
    }
}
