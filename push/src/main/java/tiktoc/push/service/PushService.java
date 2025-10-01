package tiktoc.push.service;

import tiktoc.common.dto.message.*;

import java.util.List;

/**
 * 推送服务，处理视频房间和直播房间的消息推送，
 * 数据流向：message-srv->mq->pushJob->messageHandler->pushJob->comet-srv
 *
 * @author huangqiang 2025/4/24 下午9:18
 * @version 1.0
 * @since 1.0
 */
public interface PushService {
    /**
     * 删除视频room
     */
    void deleteVideoRoom(String videoRoomId);

    /**
     * 删除直播room
     */
    void deleteLiveRoom(String liveRoomId);

    /**
     * 消费MQ推送的弹幕消息
     */
    void consumeVideoRoomMessage(List<BroadcastVideoRoomReq> messages);

    /**
     * 消费MQ推送的直播消息
     */
    void consumeLiveRoomMessage(List<BroadcastLiveRoomReq> messages);

    /**
     * 消费MQ推送的全员广播消息
     */
    void consumeBroadcastMessage(BroadcastReq message);

    /**
     * 消费MQ推送的用户room控制消息
     */
    void consumeRoomCtl(List<RoomCtlReq> messages);

    /**
     * 消费MQ推送的成员私信消息
     */
    void consumeMemberMessage(List<PushMembersReq> messages);

    /**
     * 从video-room接受批量缓冲消息并推送到目标room
     */
    void broadcastVideoRoom(byte[] data);

    /**
     * 从MQ接受用户room控制信令到目标room
     */
    void pushRoomCtlToRoom(RoomCtlReq message);

    /**
     * 从live-room接受批量缓冲消息并推送到目标room
     */
    void broadcastLiveRoom(byte[] data);
}
