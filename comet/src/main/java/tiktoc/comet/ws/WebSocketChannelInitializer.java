package tiktoc.comet.ws;


import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;
import io.netty.handler.codec.http.websocketx.extensions.compression.WebSocketServerCompressionHandler;
import io.netty.handler.stream.ChunkedWriteHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tiktoc.comet.service.ChannelManageService;

import java.util.concurrent.TimeUnit;

/**
 * websocket建立连接处理器
 */
@Slf4j
@Component
public class WebSocketChannelInitializer extends ChannelInitializer<SocketChannel> {

    // 业务处理器
    private final WebSocketMessageHandler webSocketMessageHandler;
    private final ChannelManageService manageService;

    @Value("${netty.websocket.path:/ws}")
    private String websocketPath;

    @Value("${netty.websocket.max-frame-size:655360}")
    private int maxFrameSize;

    @Value("${netty.websocket.handshake-timeout:10000}")
    private long handshakeTimeout;

    @Value("${netty.websocket.idle-timeout:30}")
    private int idleTimeout;

    @Autowired
    public WebSocketChannelInitializer(WebSocketMessageHandler webSocketMessageHandler,
                                       ChannelManageService manageService) {
        this.webSocketMessageHandler = webSocketMessageHandler;
        this.manageService = manageService;
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        try {
            validateConfiguration();

            ChannelPipeline pipeline = ch.pipeline();

            // WebSocket握手基于HTTP协议
            pipeline.addLast("http-codec", new HttpServerCodec());

            // 支持异步发送大的码流
            pipeline.addLast("chunked-write", new ChunkedWriteHandler());

            // 将多个Http消息部分组合成一个完整的Http消息，用于在WebSocket握手时，可能有多个HTTP片段需要聚合
            pipeline.addLast("http-aggregator", new HttpObjectAggregator(65536));

            // WebSocket认证处理器
            pipeline.addLast("websocket-auth", new WebSocketAuthHandler(websocketPath, manageService));

            // 对WebSocket数据压缩
            pipeline.addLast("websocket-compression", new WebSocketServerCompressionHandler());

            // 使用自定义的协议处理器, 允许 Ping 帧透传
            pipeline.addLast("websocket-protocol", new CustomWebSocketServerProtocolHandler(createWebSocketConfig()));

            // 心跳检测处理器
            // readerIdleTime: 读空闲超时 (秒), 触发 userEventTriggered (IdleState.READER_IDLE)
            // writerIdleTime: 写空闲超时 (秒), 触发 userEventTriggered (IdleState.WRITER_IDLE)
            // allIdleTime: 读写都空闲超时 (秒), 触发 userEventTriggered (IdleState.ALL_IDLE)
            // 配置的秒数读超时关闭连接
            pipeline.addLast("idle-state", new IdleStateHandler(idleTimeout, 0, 0, TimeUnit.SECONDS));

            // 自定义的消息处理器
            // WebSocketServerProtocolHandler会将解码后的WebSocket帧传递给它
            pipeline.addLast("websocket-handler", webSocketMessageHandler);

            log.debug("WebSocket pipeline initialized for channel: {}", ch.id());

        } catch (Exception e) {
            log.error("Failed to initialize WebSocket channel pipeline", e);
            ch.close();
        }
    }

    /**
     * 验证配置参数
     */
    private void validateConfiguration() {
        if (!StringUtils.hasText(websocketPath)) {
            throw new IllegalStateException("WebSocket path cannot be empty");
        }

        if (maxFrameSize <= 0 || maxFrameSize > 10 * 1024 * 1024) {
            throw new IllegalStateException("Invalid max frame size: " + maxFrameSize);
        }

        if (handshakeTimeout <= 0) {
            throw new IllegalStateException("Invalid handshake timeout: " + handshakeTimeout);
        }

        if (idleTimeout <= 0) {
            throw new IllegalStateException("Invalid idle timeout: " + idleTimeout);
        }
    }

    /**
     * 创建WebSocket协议配置
     */
    private WebSocketServerProtocolConfig createWebSocketConfig() {
        return WebSocketServerProtocolConfig.newBuilder()
                .websocketPath(websocketPath)
                .allowExtensions(true)
                .maxFramePayloadLength(maxFrameSize)
                .allowMaskMismatch(false)
                .checkStartsWith(true)
                .handshakeTimeoutMillis(handshakeTimeout)
                .handleCloseFrames(false)
                .dropPongFrames(false)
                .build();
    }
}