package tiktoc.leaderboard.dao;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.MqTopic;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.dto.SendGiftEvent;
import tiktoc.leaderboard.service.SendGiftService;

import java.util.List;

/**
 * 礼物事件消费者
 */
@Slf4j
@Component
public class SendGiftEventConsumer {
    private final RedisService redisService;
    private final SendGiftService sendGiftService;
    // 幂等键最大生命周期
    @Value("${idempotency-key.expire}")
    private int MAX_IDEMPOTENCY_KEY_EXPIRE_TIME;

    @Autowired
    public SendGiftEventConsumer(SendGiftService sendGiftService, RedisService redisService) {
        this.sendGiftService = sendGiftService;
        this.redisService = redisService;
    }


    @KafkaListener(
            topics = MqTopic.SEND_GIFT_EVENT_TOPIC,
            groupId = "send-gift-event-batch-consumer-group",
            containerFactory = "batchKafkaListenerContainerFactory")
    public void consumeBatch(List<SendGiftEvent> messages,
                             Acknowledgment acknowledgment,
                             @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                             @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions) {
        try {
            log.info("BATCH: Received {} Send Gift Messages from topic: {}, partitions: {}",
                    messages.size(), topic, partitions);
            // 批量处理消息
            for (SendGiftEvent event : messages) {
                // 幂等检查
                String idempotencyKey = event.getIdempotencyKey();
                Long roomId = event.getRoomId(); // 修正：使用roomId而不是sessionId
                if (idempotencyCheck(roomId, idempotencyKey)) {
                    // 触发与该礼物相关的多个榜单跟新
                    sendGiftService.updateRankToType(event);
                    addIdempotencyKey(roomId, idempotencyKey);
                }
            }
            // 手动提交offset
            acknowledgment.acknowledge();
            log.debug("BATCH: Successfully processed and acknowledged {} messages", messages.size());

        } catch (Exception e) {
            log.error("BATCH: Error processing send gift messages", e);
            // 不调用acknowledge()，让消息重试
            throw e;
        }
    }

    /**
     * 检查幂等键是否被消费
     */
    private boolean idempotencyCheck(Long roomId, String idempotencyKey) {
        // key=time+":"+uuid
        long timeStamp = Long.parseLong(idempotencyKey.substring(0, idempotencyKey.indexOf(":")));
        // 检查幂等键是否过期，过期直接返回false，防止redis保存大量幂等键
        if (timeStamp < System.currentTimeMillis() - MAX_IDEMPOTENCY_KEY_EXPIRE_TIME) {
            log.warn("Idempotency key expired: {}", idempotencyKey);
            return false;
        }
        // 每个直播保存一个消费的幂等键，避免重复消费
        String key = CacheKeyPrefix.CONSUMED_IDEMPOTENCY_KEY_PREFIX + roomId;
        // 如果幂等键不存在，说明未处理过，返回true；如果存在，说明已处理过，返回false
        return !redisService.inSet(key, idempotencyKey);
    }

    /**
     * 保存幂等键
     */
    private void addIdempotencyKey(Long roomId, String idempotencyKey) {
        // 每个直播保存一个消费的幂等键，避免重复消费
        String key = CacheKeyPrefix.CONSUMED_IDEMPOTENCY_KEY_PREFIX + roomId;
        redisService.setAdd(key, idempotencyKey, MAX_IDEMPOTENCY_KEY_EXPIRE_TIME);
    }


    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.SEND_GIFT_EVENT_TOPIC + ".DLT", groupId = "send-gift-event-batch-consumer-group-dlt")
    public void filterEventDltListen(ConsumerRecord<String, SendGiftEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}