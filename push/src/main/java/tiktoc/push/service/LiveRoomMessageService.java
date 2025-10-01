package tiktoc.push.service;

import org.springframework.beans.factory.DisposableBean;

/**
 * 直播房间消息处理器
 *
 * @author huangqiang
 */
public interface LiveRoomMessageService extends DisposableBean {
    /**
     * 将压缩后的批量消息推动到指定房间
     */
    void pushLiveRoom(byte[] payload);
}
