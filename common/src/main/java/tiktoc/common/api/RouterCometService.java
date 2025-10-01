package tiktoc.common.api;

import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.common.dto.message.RoomCtlReq;

/**
 * 带路由功能的comet服务，用户向指定用户发送消息，和对用户进出房间执行控制操作
 */
public interface RouterCometService {
    /**
     * 向指定成员集合推送消息。
     */
    void pushMembers(PushMembersReq req);

    /**
     * 对用户进出房间执行控制操作
     */
    void roomOps(RoomCtlReq roomCtlReq);
}
