package tiktoc.comet.ws;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.comet.service.ChannelManageService;

import java.util.concurrent.atomic.AtomicLong;

/**
 * @author huangqiang 2025/4/23 上午11:12
 * @version 1.0
 * @since 1.0
 * 连接生命周期行为管理
 */
@Component
@Slf4j
// 标记该Handler可以被多个Channel安全共享 (如果Handler无状态或状态管理是线程安全的)
@ChannelHandler.Sharable
public class WebSocketMessageHandler extends SimpleChannelInboundHandler<WebSocketFrame> implements DisposableBean {

    private final ChannelManageService channelManageService;
    // 连接计数器
    private final AtomicLong activeConnections = new AtomicLong(0);
    private final AtomicLong totalConnections = new AtomicLong(0);

    @Autowired
    public WebSocketMessageHandler(ChannelManageService channelManageService) {
        this.channelManageService = channelManageService;
    }

    /**
     * 当WebSocket连接建立完成后调用
     */
    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        Channel incoming = ctx.channel();
        long active = activeConnections.incrementAndGet();
        long total = totalConnections.incrementAndGet();

        log.info("Client connected: {}, Active connections: {}, Total connections: {}",
                incoming.remoteAddress(), active, total);
    }

    /**
     * 当WebSocket连接断开后调用
     */
    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        Channel incoming = ctx.channel();
        long active = activeConnections.decrementAndGet();

        log.info("Client disconnected: {}, Active connections: {}", incoming.remoteAddress(), active);

        try {
            channelManageService.exitConnect(incoming);
            log.debug("Successfully processed member exit for channel: {}", incoming.id());
        } catch (Exception e) {
            log.error("Error processing member exit for channel: {}", incoming.id(), e);
        }
    }

    /**
     * 处理接收到的WebSocket帧
     */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        log.debug("Received WebSocket frame: {} from {}",
                frame.getClass().getSimpleName(), ctx.channel().remoteAddress());

        try {
            switch (frame) {
                case PingWebSocketFrame pingFrame -> handlePingFrame(ctx, pingFrame);
                case PongWebSocketFrame pongFrame -> handlePongFrame(ctx, pongFrame);
                case CloseWebSocketFrame closeFrame -> handleCloseFrame(ctx, closeFrame);
                case TextWebSocketFrame textFrame -> handleTextFrame(ctx, textFrame);
                case BinaryWebSocketFrame binaryFrame -> handleBinaryFrame(ctx, binaryFrame);
                case null, default -> {
                    log.warn("Received unhandled frame type: {} from {}",
                            frame != null ? frame.getClass().getSimpleName() : "null",
                            ctx.channel().remoteAddress());
                    ReferenceCountUtil.release(frame);
                }
            }
        } catch (Exception e) {
            log.error("Error processing WebSocket frame from {}", ctx.channel().remoteAddress(), e);
            ReferenceCountUtil.release(frame);
        }
    }

    /**
     * 处理Ping帧，解析更新watchAt,返回room在线人数，更新心跳信号
     */
    private void handlePingFrame(ChannelHandlerContext ctx, PingWebSocketFrame frame) {
        Channel incoming = ctx.channel();
        try {
            int onlineCount = channelManageService.onPing(incoming, frame);
            // 用在线人数覆盖返回
            ByteBuf pongPayload = Unpooled.buffer(4);
            pongPayload.writeInt(onlineCount);
            PongWebSocketFrame pongFrame = new PongWebSocketFrame(pongPayload);
            ctx.writeAndFlush(pongFrame).addListener(f -> {
                if (!f.isSuccess()) {
                    log.warn("Failed to send pong response to {}", incoming.remoteAddress(), f.cause());
                } else {
                    log.debug("Sent pong to {} (online={})",
                            incoming.remoteAddress(), onlineCount);
                }
            });
            log.info("Processed ping from {},  onlineCount={}",
                    incoming.remoteAddress(), onlineCount);
        } catch (Exception e) {
            log.error("Error handling ping frame from {}", incoming.remoteAddress(), e);
            sendErrorPong(ctx);
        }
    }

    /**
     * 发送错误的Pong响应
     */
    private void sendErrorPong(ChannelHandlerContext ctx) {
        try {
            ByteBuf errorPayload = Unpooled.buffer(4);
            errorPayload.writeInt(-1); // 错误标识
            PongWebSocketFrame errorPong = new PongWebSocketFrame(errorPayload);
            ctx.writeAndFlush(errorPong);
        } catch (Exception e) {
            log.error("Failed to send error pong", e);
        }
    }

    private void handlePongFrame(ChannelHandlerContext ctx, PongWebSocketFrame frame) {
        // 处理客户端回复的 Pong 数据
        try {
            ByteBuf payload = frame.content();
            if (payload != null && payload.readableBytes() > 0) {
                log.debug("Received pong from {} with {} bytes",
                        ctx.channel().remoteAddress(), payload.readableBytes());
            }
        } catch (Exception e) {
            log.warn("Error processing pong frame from {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleCloseFrame(ChannelHandlerContext ctx, CloseWebSocketFrame frame) {
        // 因为禁用了 WebSocketServerProtocolHandler 的自动处理，需要手动关闭
        try {
            int statusCode = frame.statusCode();
            String reasonText = frame.reasonText();

            log.info("Received close frame from {}: Status={}, Reason={}",
                    ctx.channel().remoteAddress(), statusCode, reasonText);

            // 回复Close帧并关闭连接
            CloseWebSocketFrame responseFrame = new CloseWebSocketFrame(statusCode, reasonText);
            ctx.writeAndFlush(responseFrame).addListener(ChannelFutureListener.CLOSE);

        } catch (Exception e) {
            log.error("Error handling close frame from {}", ctx.channel().remoteAddress(), e);
            ctx.close();
        }
    }

    private void handleTextFrame(ChannelHandlerContext ctx, TextWebSocketFrame frame) {
        // 处理正常的文本业务消息
        try {
            String request = frame.text();
            if (request != null && !request.trim().isEmpty()) {
                log.debug("Received text message from {}: length={}",
                        ctx.channel().remoteAddress(), request.length());
                // 这里可以添加具体的业务逻辑处理
            }
        } catch (Exception e) {
            log.error("Error handling text frame from {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleBinaryFrame(ChannelHandlerContext ctx, BinaryWebSocketFrame frame) {
        // 处理正常的二进制业务消息
        try {
            ByteBuf content = frame.content();
            if (content != null && content.readableBytes() > 0) {
                log.debug("Received binary message from {}: size={} bytes",
                        ctx.channel().remoteAddress(), content.readableBytes());
                // 这里可以添加具体的业务逻辑处理
            }
        } catch (Exception e) {
            log.error("Error handling binary frame from {}", ctx.channel().remoteAddress(), e);
        }
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        log.debug("Handler added for channel: {}", ctx.channel().id());
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        log.debug("Handler removed for channel: {}", ctx.channel().id());
    }

    /**
     * 处理Handler过程中的异常
     */
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        Channel incoming = ctx.channel();
        log.error("Exception caught for client {}: {}", incoming.remoteAddress(), cause.getMessage(), cause);

        // 优雅关闭连接
        if (ctx.channel().isActive()) {
            ctx.close().addListener(future -> {
                if (future.isSuccess()) {
                    log.debug("Channel closed successfully after exception");
                } else {
                    log.warn("Failed to close channel after exception", future.cause());
                }
            });
        }
    }

    /**
     * 处理各种事件
     */
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        try {
            switch (evt) {
                case WebSocketServerProtocolHandler.HandshakeComplete handshakeComplete -> {
                    // WebSocket 握手成功完成事件
                    log.info("WebSocket handshake completed for {}, selected subprotocol: {}",
                            ctx.channel().remoteAddress(), handshakeComplete.selectedSubprotocol());
                    // 进入用户连接
                    channelManageService.enterConnect(ctx.channel());
                    log.debug("Member signed to default room for channel: {}", ctx.channel().id());
                }
                case IdleStateEvent idleEvent -> handleIdleEvent(ctx, idleEvent);
                default -> super.userEventTriggered(ctx, evt);
            }
        } catch (Exception e) {
            log.error("Error handling user event: {}", evt, e);
            super.userEventTriggered(ctx, evt);
        }
    }

    /**
     * 处理空闲事件
     */
    private void handleIdleEvent(ChannelHandlerContext ctx, IdleStateEvent event) {
        if (event.state() == IdleState.READER_IDLE) {
            // 读超时，表示长时间未收到客户端消息（包括心跳）
            log.warn("Reader idle timeout for client: {}, closing connection", ctx.channel().remoteAddress());

            // 发送关闭帧
            CloseWebSocketFrame closeFrame = new CloseWebSocketFrame(1001, "Connection timeout");
            ctx.writeAndFlush(closeFrame).addListener(ChannelFutureListener.CLOSE);
        }
    }

    /**
     * 获取连接统计信息
     */
    public String getConnectionStats() {
        return String.format("Active connections: %d, Total connections: %d",
                activeConnections.get(), totalConnections.get());
    }

    @Override
    public void destroy() {
        log.info("WebSocketMessageHandler is shutting down...");
        log.info("Final connection stats: {}", getConnectionStats());
    }
}
