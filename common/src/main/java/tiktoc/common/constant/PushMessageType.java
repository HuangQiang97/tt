package tiktoc.common.constant;

/**
 * 推送消息类型常量定义
 *
 * @author huangqiang 2025/4/23 下午4:38
 * @version 1.0
 * @since 1.0
 */
public enum PushMessageType {
    // 私信
    PUSH_MSG_PRIVATE(),

    // 视频弹幕
    PUSH_MSG_VIDEO_ROOM(),

    // 广播消息
    PUSH_MSG_BROADCAST(),

    // 直播消息
    PUSH_MSG_LIVE_ROOM(),

    // 伪视频弹幕消息，用于消息被限流，给用户通过私信通道发送该消息，提升用户体验
    FAKE_MSG_VIDEO_ROOM(),

    // 伪直播消息，用于消息被限流，给用户通过私信通道发送该消息，提升用户体验
    FAKE_MSG_LIVE_ROOM();

    PushMessageType() {
    }
}