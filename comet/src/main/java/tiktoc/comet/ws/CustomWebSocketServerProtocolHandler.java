package tiktoc.comet.ws;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import lombok.extern.slf4j.Slf4j;

/**
 * 自定义 WebSocket 协议处理器
 * 不再自动发送 Pong，将 Ping 帧透传给后续业务 Handler
 */
@Slf4j
public class CustomWebSocketServerProtocolHandler extends WebSocketServerProtocolHandler {

    public CustomWebSocketServerProtocolHandler(WebSocketServerProtocolConfig config) {
        super(config);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof PingWebSocketFrame ping) {
            // 直接透传给后续业务处理器
            ctx.fireChannelRead(ping.retain());
            return;
        }
        // 其他帧仍按原逻辑
        super.channelRead(ctx, msg);
    }
}

