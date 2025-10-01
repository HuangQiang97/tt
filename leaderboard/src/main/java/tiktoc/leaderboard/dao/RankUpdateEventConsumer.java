package tiktoc.leaderboard.dao;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.MqTopic;
import tiktoc.leaderboard.dto.RankUpdateEvent;
import tiktoc.leaderboard.service.UpdateLeaderboardService;

import java.util.List;

/**
 * 榜单更新事件消费者
 */
@Slf4j
@Component
public class RankUpdateEventConsumer {
    private final UpdateLeaderboardService updateLeaderboardService;

    @Autowired
    public RankUpdateEventConsumer(UpdateLeaderboardService updateLeaderboardService) {
        this.updateLeaderboardService = updateLeaderboardService;
    }


    @KafkaListener(
            topics = MqTopic.UPDATE_RANK_EVENT_TOPIC,
            groupId = "update-rank-batch-consumer-group",
            containerFactory = "batchKafkaListenerContainerFactory")
    public void consumeBatch(List<RankUpdateEvent> messages,
                             Acknowledgment acknowledgment,
                             @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                             @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions) {

        try {
            log.info("BATCH: Received {} Update Rank Messages from topic: {}, partitions: {}",
                    messages.size(), topic, partitions);
            // 批量处理消息
            for (RankUpdateEvent event : messages) {
                // 调用更新榜单排名的服务
                updateLeaderboardService.update(event);
            }
            // 手动提交offset
            acknowledgment.acknowledge();
            log.debug("BATCH: Successfully processed and acknowledged {} messages", messages.size());

        } catch (Exception e) {
            log.error("BATCH: Error processing update rank messages", e);
            // 不调用acknowledge()，让消息重试
            throw e;
        }
    }


    // 监听DLT的消费者来处理无法处理的消息
    @KafkaListener(topics = MqTopic.UPDATE_RANK_EVENT_TOPIC + ".DLT", groupId = "update-rank-batch-consumer-group-dlt")
    public void filterEventDltListen(ConsumerRecord<String, RankUpdateEvent> dataRecord) {
        log.error("Received message in DLT: Partition={}, Offset={}, Key={}, Value={}",
                dataRecord.partition(), dataRecord.offset(), dataRecord.key(), dataRecord.value());
    }

}