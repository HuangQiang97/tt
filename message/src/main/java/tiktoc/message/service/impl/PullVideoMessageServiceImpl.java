package tiktoc.message.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.dto.message.BulletMessageVo;
import tiktoc.message.service.MessageCacheService;

import java.util.List;

/**
 * 获取弹幕数据
 *
 * @author huangqiang 2025/4/27 下午10:11
 * @version 1.0
 * @since 1.0
 */
@Service
public class PullVideoMessageServiceImpl implements tiktoc.message.service.PullVideoMessageService {
    private final MessageCacheService cacheService;

    @Autowired
    public PullVideoMessageServiceImpl(MessageCacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * 获取指定视频在特定播放时间范围内的弹幕
     */
    @Override
    public List<BulletMessageVo> getMessagesAt(Long videoId, Integer messageAt) {
        return cacheService.getMessageAt(videoId, messageAt);
    }
}