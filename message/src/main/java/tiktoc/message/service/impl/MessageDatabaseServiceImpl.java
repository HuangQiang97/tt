package tiktoc.message.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.mbg.mapper.MmsBulletMessageShowMapper;
import tiktoc.mbg.model.MmsBulletMessageShow;
import tiktoc.mbg.model.MmsBulletMessageShowExample;
import tiktoc.message.service.MessageDatabaseService;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息数据库访问服务实现
 */
@Slf4j
@Service
public class MessageDatabaseServiceImpl implements MessageDatabaseService {

    private final MmsBulletMessageShowMapper messageShowMapper;
    private final ObjectMapper objectMapper;

    @Autowired
    public MessageDatabaseServiceImpl(MmsBulletMessageShowMapper messageShowMapper,
                                      ObjectMapper objectMapper) {
        this.messageShowMapper = messageShowMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<BulletMessageVo> initMessagesFromDatabase(Long roomId, Integer minute) {

        MmsBulletMessageShow messageShow = messageShowMapper.selectByPrimaryKey(roomId, minute);
        if (messageShow == null || messageShow.getMessageList() == null) {
            log.debug("No messages found for room {} at minute {}", roomId, minute);
            return Collections.emptyList();
        }
        List<BulletMessageVo> messages;
        try {
            // 解析JSON格式的消息列表
            messages = objectMapper.readValue(
                    messageShow.getMessageList(),
                    new TypeReference<>() {
                    }
            );
        } catch (Exception e) {
            log.error("Failed to load messages for room {} at minute {} from database", roomId, minute, e);
            return Collections.emptyList();
        }
        log.debug("Loaded {} messages for room {} at minute {} from database",
                messages.size(), roomId, minute);
        return messages;


    }

    /**
     * 加载视频的全部派消息片段
     */
    @Override
    public Map<Integer, List<BulletMessageVo>> initMessagesFromDatabase(Long videoId) {
        MmsBulletMessageShowExample ex = new MmsBulletMessageShowExample();
        ex.createCriteria().andRoomIdEqualTo(videoId);
        List<MmsBulletMessageShow> messageShows = messageShowMapper.selectByExample(ex);
        if (messageShows == null || messageShows.isEmpty()) {
            log.debug("No messages found for video {}", videoId);
            return Collections.emptyMap();
        }
        Map<Integer, List<BulletMessageVo>> messagesByMinute = new HashMap<>();
        for (MmsBulletMessageShow messageShow : messageShows) {
            try {
                List<BulletMessageVo> messages = objectMapper.readValue(
                        messageShow.getMessageList(),
                        new TypeReference<>() {
                        }
                );
                messagesByMinute.put(messageShow.getMessageAt(), messages);
            } catch (Exception e) {
                log.error("Failed to load messages for video {} at minute {} from database",
                        videoId, messageShow.getMessageAt(), e);
            }
        }
        log.debug("Loaded messages for video {} with {} minutes", videoId, messagesByMinute.size());
        return messagesByMinute;
    }

}
