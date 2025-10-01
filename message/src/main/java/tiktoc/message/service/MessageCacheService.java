package tiktoc.message.service;

import tiktoc.common.dto.message.BulletMessageVo;

import java.util.List;

/**
 * 从缓存获取消息服务
 */
public interface MessageCacheService {
    /**
     * 获取指定视频在特定播放时间范围内的弹幕
     */
    List<BulletMessageVo> getMessageAt(Long videoId, Integer minute);

}
