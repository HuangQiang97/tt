package tiktoc.message.service;

import tiktoc.common.dto.message.BulletMessageVo;

import java.util.List;

/**
 * 获取弹幕数据
 *
 * @author huangqiang 2025/4/27 下午10:11
 * @version 1.0
 * @since 1.0
 */
public interface PullVideoMessageService {
    /**
     * 获取指定视频在特定播放时间范围内的弹幕
     */
    List<BulletMessageVo> getMessagesAt(Long videoId, Integer messageAt);
}
