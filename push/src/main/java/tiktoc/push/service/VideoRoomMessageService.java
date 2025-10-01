package tiktoc.push.service;

import org.springframework.beans.factory.DisposableBean;

/**
 * 视频房间消息处理器
 *
 * @author huangqiang
 */
public interface VideoRoomMessageService extends DisposableBean {
    // 消费视频房间消息
    void pushVideoRoom(byte[] payload);
}
