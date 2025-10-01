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
import tiktoc.common.constant.MqTopic;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.post.service.PostCounterService;

/**
 * 查看、转发、评论、点赞事件消费者
 */
@Slf4j
@Component
public class PostInteractionEventConsumer {

    private final PostCounterService postCounterService;

    @Autowired
    public PostInteractionEventConsumer(PostCounterService postCounterService
    ) {
        this.postCounterService = postCounterService;

    }

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 5000),
            include = {DataAccessException.class, NonTransientDataAccessException.class},
            dltStrategy = DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(topics = MqTopic.MEMBER_POST_INTERACTION_TOPIC,
            groupId = "redis-counter-update-group",
            containerFactory = "kafkaListenerContainerFactory")
    public void consume(ConsumerRecord<String, PostInteractionDto> dataRecord, Acknowledgment acknowledgment) {
        log.info("Received post interaction event: topic={}, partition={}, offset={}, key={}, value={}",
                dataRecord.topic(), dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());

        PostInteractionDto msg = dataRecord.value();
        if (msg == null) {
            log.warn("Received null event, skipping processing");
            acknowledgment.acknowledge();
            return;
        }
        if (!isValidCounterMessage(msg)) {
            log.warn("Invalid counter message: {}", msg);
            acknowledgment.acknowledge();
            return;
        }
        // 交互计数
        switch (msg.getType()) {
            case VIEW:
                postCounterService.incrViewCount(msg.getPostId());
                break;
            case LIKE:
                postCounterService.incrLikeCount(msg.getMemberId(), msg.getPostId(), msg.getTimestamp());
                break;
            case COMMENT:
                postCounterService.incrCommentCount(msg.getPostId());
                break;
            case FORWARD:
                postCounterService.incrForwardCount(msg.getPostId());
                break;
            default:
        }
        acknowledgment.acknowledge();

    }

    private boolean isValidCounterMessage(PostInteractionDto msg) {
        PostInteractionDto.InteractionType type = msg.getType();
        if (type != PostInteractionDto.InteractionType.LIKE &&
                type != PostInteractionDto.InteractionType.COMMENT &&
                type != PostInteractionDto.InteractionType.FORWARD &&
                type != PostInteractionDto.InteractionType.VIEW) {
            return false;
        }
        if (msg.getMemberId() == null) {
            return false;
        }
        return msg.getPostId() != null;
    }

    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.MEMBER_POST_INTERACTION_TOPIC + ".DLT", groupId = "redis-counter-update-group-dlt")
    public void filterEventDltListen(ConsumerRecord<String, PostInteractionDto> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}