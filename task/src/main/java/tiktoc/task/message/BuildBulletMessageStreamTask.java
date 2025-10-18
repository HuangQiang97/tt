package tiktoc.task.message;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.mbg.mapper.MmsBulletMessageMapper;
import tiktoc.mbg.mapper.MmsBulletMessageShowMapper;
import tiktoc.mbg.model.MmsBulletMessage;
import tiktoc.mbg.model.MmsBulletMessageExample;
import tiktoc.mbg.model.MmsBulletMessageShow;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 弹幕筛选系统，每日定时读取全部弹幕，筛选出要展示的弹幕，存入message_show表中
 */
@Slf4j
@Component
public class BuildBulletMessageStreamTask {
    private final MmsBulletMessageMapper messageMapper;
    private final MmsBulletMessageShowMapper messageShowMapper;
    private final ObjectMapper objectMapper;
    private final Random random;

    @Autowired
    public BuildBulletMessageStreamTask(MmsBulletMessageMapper messageMapper,
                                        MmsBulletMessageShowMapper messageShowMapper,
                                        ObjectMapper objectMapper) {
        this.messageMapper = messageMapper;
        this.messageShowMapper = messageShowMapper;
        this.objectMapper = objectMapper;
        this.random = new Random();
    }

    @PostConstruct
    @Scheduled(cron = "${tasks.message-stream.cron}")
    public void buildBulletMessageStream() {
        log.info("Starting bullet message stream build task...");

        MmsBulletMessageExample example = new MmsBulletMessageExample();
        MmsBulletMessageExample.Criteria criteria = example.createCriteria();
        criteria.andRoomIdIsNotNull();
        example.setDistinct(true);

        List<MmsBulletMessage> roomMessages = messageMapper.selectByExample(example);
        Set<Long> roomIds = roomMessages.stream()
                .map(MmsBulletMessage::getRoomId)
                .collect(Collectors.toSet());
        log.info("Found {} rooms with bullet messages", roomIds.size());

        for (Long roomId : roomIds) {
            processRoomMessages(roomId);
        }
        log.info("Bullet message stream build task completed successfully");
    }

    /**
     * 获取筛选某个room弹幕
     */
    private void processRoomMessages(Long roomId) {
        try {
            // 查询房间的消息，按时间升序
            MmsBulletMessageExample example = new MmsBulletMessageExample();
            MmsBulletMessageExample.Criteria criteria = example.createCriteria();
            criteria.andRoomIdEqualTo(roomId);
            example.setOrderByClause("message_at asc");

            List<MmsBulletMessage> messages = messageMapper.selectByExample(example);

            if (messages.isEmpty()) {
                return;
            }

            // 按分钟聚合消息
            Map<Integer, List<BulletMessageVo>> messagesByMinute = new HashMap<>();

            for (MmsBulletMessage message : messages) {
                Integer minuteTimestamp = message.getMessageAt() / 60;
                messagesByMinute.computeIfAbsent(minuteTimestamp, k -> new ArrayList<>())
                        .add(new BulletMessageVo(
                                message.getId(),
                                message.getContent(),
                                message.getMessageAt()));
            }

            // 按分钟保存聚合结果
            for (Map.Entry<Integer, List<BulletMessageVo>> entry : messagesByMinute.entrySet()) {
                Integer minuteTimestamp = entry.getKey();
                List<BulletMessageVo> messageContents = entry.getValue();

                // 此处应该由推荐系统完成，此处简化打乱顺序后随机32条消息
                List<BulletMessageVo> shuffledMessages = new ArrayList<>(messageContents);
                Collections.shuffle(shuffledMessages, random);

                List<BulletMessageVo> limitedMessages = shuffledMessages.stream()
                        .limit(32)
                        .sorted(Comparator.comparingInt(BulletMessageVo::getMessageAt))
                        .toList();


                // 将消息列表转换为JSON字符串
                String messageListJson = objectMapper.writeValueAsString(limitedMessages);

                MmsBulletMessageShow existingShow = messageShowMapper.selectByPrimaryKey(roomId, minuteTimestamp);
                if (existingShow != null) {
                    // 更新
                    existingShow.setMessageList(messageListJson);
                    messageShowMapper.updateByPrimaryKeyWithBLOBs(existingShow);
                    log.debug("Updated bullet message show for room {} at minute {}", roomId, minuteTimestamp);
                } else {
                    // 插入
                    MmsBulletMessageShow messageShow = new MmsBulletMessageShow();
                    messageShow.setRoomId(roomId);
                    messageShow.setMessageAt(minuteTimestamp);
                    messageShow.setMessageList(messageListJson);
                    messageShowMapper.insert(messageShow);
                    log.debug("Inserted bullet message show for room {} at minute {}", roomId, minuteTimestamp);
                }
            }

            log.debug("Processed {} minute buckets for room {}", messagesByMinute.size(), roomId);

        } catch (Exception e) {
            log.error("Error processing messages for room {}", roomId, e);
        }
    }
}
