package tiktoc.message.service;

import tiktoc.common.dto.message.BulletMessageVo;

import java.util.List;
import java.util.Map;

/**
 * 消息数据库访问服务接口
 */
public interface MessageDatabaseService {

    /**
     * 从数据库加载指定房间和分钟的弹幕消息
     */
    List<BulletMessageVo> initMessagesFromDatabase(Long roomId, Integer minute);

    /**
     * 加载视频的全部派消息片段
     */
    Map<Integer, List<BulletMessageVo>> initMessagesFromDatabase(Long videoId);
}
