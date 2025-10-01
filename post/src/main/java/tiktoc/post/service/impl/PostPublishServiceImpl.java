package tiktoc.post.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sankuai.inf.leaf.IDGen;
import com.sankuai.inf.leaf.common.Result;
import com.sankuai.inf.leaf.common.Status;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.exception.ApiException;
import tiktoc.common.service.RedisService;
import tiktoc.post.dao.PostPublishEventProvider;
import tiktoc.post.service.PostPublishService;

import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Slf4j
public class PostPublishServiceImpl implements PostPublishService {

    private final RedisService redisService;
    private final PostPublishEventProvider postPublishEventProvider;
    private final IDGen snowflake;

    @Autowired
    public PostPublishServiceImpl(RedisService redisService, PostPublishEventProvider postPublishEventProvider, IDGen snowflake, ObjectMapper objectMapper) {
        this.redisService = redisService;
        this.postPublishEventProvider = postPublishEventProvider;
        this.snowflake = snowflake;
    }

    @Override
    public long publish(PostPublish dto) {
        // 分配snowflake ID
        Result idResult = snowflake.get();
        if (idResult.getStatus() != Status.SUCCESS) {
            log.error("获取雪花ID失败，状态码: {}", idResult.getStatus());
            throw new ApiException(ResultCode.ID_GENERATION_FAILED);
        }
        long postId = idResult.getId();
        dto.setId(postId);
        dto.setCreateTime(new Date());
        Long memberId = dto.getMemberId();

        try {
            // 立即加到发件箱并保存内容
            putPostOutbox(memberId, postId, dto.getCreateTime().getTime());
            updateOutboxCheckSum(memberId);
            savePost(dto);
            // 发送MQ消息触发异步事件
            postPublishEventProvider.send(dto);
            return postId;
        } catch (Exception e) {
            log.error("发布帖子失败，postId: {}, memberId: {}", postId, memberId, e);
            // 回滚Redis操作
            rollbackPostPublish(memberId, postId);
            throw new ApiException(ResultCode.POST_PUBLISH_FAILED);
        }
    }

    /**
     * 回滚发布操作
     */
    private void rollbackPostPublish(Long memberId, Long postId) {
        try {
            String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
            String contentKey = CacheKeyPrefix.POST_CONTENT_PREFIX + postId;

            redisService.zSetRemove(outboxKey, postId);
            redisService.del(contentKey);
            // 重新计算checksum
            updateOutboxCheckSum(memberId);
        } catch (Exception e) {
            log.error("回滚发布操作失败，memberId: {}, postId: {}", memberId, postId, e);
        }
    }

    /**
     * 保存帖子内容到Redis
     */
    private void savePost(PostPublish dto) {
        String key = CacheKeyPrefix.POST_CONTENT_PREFIX + dto.getId();
        redisService.set(key, dto); // 修正：保存dto对象
    }

    /**
     * 加入发件箱
     */
    private void putPostOutbox(Long memberId, Long postId, long score) {
        String key = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
        redisService.zSetAdd(key, postId, score);
    }

    /**
     * 获得发帖发件箱postId，计算checkSum - 修正：按时间排序后计算哈希
     */
    private void updateOutboxCheckSum(Long memberId) {
        String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
        // 修正：获取按时间倒序排列的postId列表，确保哈希计算一致性
        List<Long> outbox = redisService.zSetRangeByScoreDesc(outboxKey, 0, Double.MAX_VALUE, Integer.MAX_VALUE)
                .stream()
                .map(ZSetMember::getValue)
                .collect(Collectors.toList());
        int hash = Objects.hash(outbox);
        String checkSumKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_CHECKSUM_PREFIX + memberId;
        redisService.set(checkSumKey, hash);
    }

}
