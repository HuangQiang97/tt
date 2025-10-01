package tiktoc.common.api;

import tiktoc.common.dto.message.BroadcastReq;

import java.io.IOException;

/**
 * 广播服务
 * 用于向video-room，live-room和全体用户广播消息
 */
public interface BroadcastCometService {
    /**
     * 向所有视频房间广播二进制消息
     *
     * @param req 已序列化的消息内容
     * @throws IOException 网络发送或序列化处理失败
     */
    void broadcastVideoRoom(byte[] req) throws IOException;

    /**
     * 向所有直播房间广播二进制消息
     *
     * @param req 已序列化的消息内容
     * @throws IOException 网络发送或序列化处理失败
     */
    void broadcastLiveRoom(byte[] req) throws IOException;

    /**
     * 广播通用消息
     *
     * @param req 广播封装
     */
    void broadcast(BroadcastReq req);


}
