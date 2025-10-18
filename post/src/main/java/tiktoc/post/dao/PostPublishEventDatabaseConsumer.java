package tiktoc.post.dao;


import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.NonTransientDataAccessException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.exception.ApiException;
import tiktoc.mbg.mapper.PmsPostCounterMapper;
import tiktoc.mbg.mapper.PmsPostMapper;
import tiktoc.mbg.model.PmsPost;
import tiktoc.mbg.model.PmsPostCounter;

import java.util.Date;

/**
 * 发布帖子事件消费者，用于保存内容和计数器数据到kv数据库
 */
@Slf4j
@Component
public class PostPublishEventDatabaseConsumer {

    private final PmsPostCounterMapper postCounterMapper;
    private final PmsPostMapper postMapper;

    @Autowired
    public PostPublishEventDatabaseConsumer(PmsPostCounterMapper postCounterMapper, PmsPostMapper postMapper) {
        this.postCounterMapper = postCounterMapper;
        this.postMapper = postMapper;

    }

    // 通过 RetryableTopic 实现自动重试和死信队列 (DLT)
    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(
            topics = MqTopic.POST_CREATION_TOPIC,
            groupId = "post-publish-event-database-consumer-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void consumeDatabasePostPublishEvent(ConsumerRecord<String, PostPublish> dataRecord, Acknowledgment acknowledgment) {
        PostPublish event = dataRecord.value();
        if (event == null) {
            log.warn("Received null event");
            acknowledgment.acknowledge();
            return;
        }

        try {
            // 先检查是否已处理过，确保幂等性
            if (isEventAlreadyProcessed(event.getId())) {
                log.info("帖子 {} 已处理过，跳过", event.getId());
                acknowledgment.acknowledge();
                return;
            }

            savePostCounter(event.getId());
            savePostContent(event);

            log.info("成功处理帖子发布事件，postId: {}, memberId: {}", event.getId(), event.getMemberId());
        } catch (Exception e) {
            log.error("处理帖子发布事件失败，postId: {}, memberId: {}: {}",
                    event.getId(), event.getMemberId(), e.getMessage(), e);
            // 不要acknowledge，让消息重试
            throw e;
        }
        acknowledgment.acknowledge();
    }

    /**
     * 检查事件是否已处理过
     */
    private boolean isEventAlreadyProcessed(Long postId) {
        return postMapper.selectByPrimaryKey(postId) != null;
    }

    /**
     * 保存帖子计数器信息
     */
    private void savePostCounter(Long postId) {
        try {
            PmsPostCounter existingCounter = postCounterMapper.selectByPrimaryKey(postId);
            if (existingCounter != null) {
                log.debug("帖子计数器已存在，postId: {}", postId);
                return;
            }

            PmsPostCounter postCounter = new PmsPostCounter();
            postCounter.setId(postId);
            postCounter.setLastSyncedAt(new Date());
            postCounter.setViewCount(0L);
            postCounter.setLikeCount(0L);
            postCounter.setCommentCount(0L);
            postCounter.setForwardCount(0L);

            int result = postCounterMapper.insert(postCounter);
            if (result <= 0) {
                throw new ApiException(ResultCode.SAVE_POST_FAILED);
            }
            log.debug("成功保存帖子计数器，postId: {}", postId);
        } catch (Exception e) {
            log.error("保存帖子计数器失败，postId: {}", postId, e);
            throw e;
        }
    }

    /**
     * 保存帖子内容
     */
    private void savePostContent(PostPublish postPublish) {
        try {
            PmsPost existingPost = postMapper.selectByPrimaryKey(postPublish.getId());
            if (existingPost != null) {
                log.debug("帖子内容已存在，postId: {}", postPublish.getId());
                return;
            }

            PmsPost post = new PmsPost();
            post.setId(postPublish.getId());
            post.setMemberId(postPublish.getMemberId());
            post.setContent(postPublish.getContent());
            post.setCreatedAt(postPublish.getCreateTime());

            int result = postMapper.insert(post);
            if (result <= 0) {
                throw new ApiException(ResultCode.SAVE_POST_FAILED);
            }
            log.debug("成功保存帖子内容，postId: {}", postPublish.getId());
        } catch (Exception e) {
            log.error("保存帖子内容失败，postId: {}", postPublish.getId(), e);
            throw e;
        }
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.POST_CREATION_TOPIC + ".DLT", groupId = "post-publish-event-database-consumer-group-dlt")
    public void followEventDltListen(ConsumerRecord<String, PostPublish> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }
}
