package tiktoc.comet.service;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import tiktoc.common.dto.message.RoomCtlReq;

/**
 * 与netty channel交互，为channel绑定信息
 *
 * @author huangqiang 2025/5/1 下午8:21
 * @version 1.0
 * @since 1.0
 */
public interface ChannelManageService {
    void setChannelAttr(ChannelHandlerContext ctx, String memberId, String platformKey);

    /**
     * netty建立连接时触发
     */
    void enterConnect(Channel channel);

    /**
     * netty断开连接时触发
     */
    void exitConnect(Channel channel);

    /**
     * 进入/离开房间
     */
    void channelOps(RoomCtlReq roomCtlReq);

    /**
     * ws ping心跳携带watchAt，更新视频房间的观看时点
     */
    void updateWatchAt(Channel channel, PingWebSocketFrame frame);

    /**
     * 返回当前连接所在room的在线人数,作为ws ping响应的载荷
     */
    int roomOnlineCount(Channel channel);

    /**
     * 回复ping 信号
     * 更新ping中携带的watchAt，返回room在线人数
     */
    int onPing(Channel incoming, PingWebSocketFrame frame);
}
