package tiktoc.push.service;

import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.common.dto.message.RoomCtlReq;

/**
 * Comet代理服务
 *
 * @author huangqiang 2025/4/23 下午10:10
 * @version 1.0
 * @since 1.0
 */
public interface CometAgentService {
    /**
     * 推送到视频 room
     */
    void pushVideoRoom(byte[] payload);

    /**
     * 推送到直播 room
     */
    void pushLiveRoom(byte[] payload);

    /**
     * 推送到成员
     */
    void pushMembers(PushMembersReq payload);

    /**
     * 全体广播
     */
    void broadcast(BroadcastReq payload);

    /**
     * 推送用的room控制信令
     */
    void pushRoomCtl(RoomCtlReq payload);
}
