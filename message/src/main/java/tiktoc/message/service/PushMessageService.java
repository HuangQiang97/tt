package tiktoc.message.service;

import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.dto.message.PushMessageReq;
import tiktoc.common.dto.message.RoomCtlReq;

/**
 * 消息推送服务
 */
public interface PushMessageService {
    /**
     * 推送消息到视频房间
     */
    void pushVideoRoom(PushMessageReq message);

    /**
     * 推送消息到直播房间
     */
    void pushLiveRoom(PushMessageReq message);

    /**
     * 推送消息到成员
     */
    void pushMembers(PushMessageReq message);

    /**
     * 广播消息
     */
    void broadcast(PushMessageReq message);

    /**
     * 控制信令
     */
    void roomCtl(RoomCtlReq roomCtlReq, MemberDto memberDto);
}
