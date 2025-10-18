package tiktoc.comet.ws;


import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * websocket启动类
 *
 * @author huangqiang 2025/4/23 上午11:09
 * @version 1.0
 * @since 1.0
 */
@Component
@Slf4j
public class WebSocketServerConfig {

    private final WebSocketChannelInitializer webSocketChannelInitializer;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean stopping = new AtomicBoolean(false);

    @Value("${netty.websocket.port}")
    private int port;
    // 允许配置 Boss 线程数，默认为 1
    @Value("${netty.boss.threads:1}")
    private int bossThreads;
    // 允许配置 Worker 线程数，0 表示 Netty 默认 (CPU*2)
    @Value("${netty.worker.threads:0}")
    private int workerThreads;
    // 允许配置 backlog，默认 1024
    @Value("${netty.so.backlog:1024}")
    private int soBacklog;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private ChannelFuture channelFuture;

    @Autowired
    public WebSocketServerConfig(WebSocketChannelInitializer webSocketChannelInitializer) {
        this.webSocketChannelInitializer = webSocketChannelInitializer;
    }

    @PostConstruct
    public void start() {
        if (!started.compareAndSet(false, true)) {
            log.warn("Netty WebSocket Server is already started");
            return;
        }

        // 验证配置
        if (!validateConfiguration()) {
            throw new IllegalStateException("Invalid Netty configuration");
        }

        // 接收连接
        bossGroup = new NioEventLoopGroup(bossThreads);
        // 处理连接的IO
        workerGroup = new NioEventLoopGroup(workerThreads);
        log.info("Netty BossGroup threads: {}, WorkerGroup threads: {}", bossThreads, workerThreads);

        try {
            ServerBootstrap bootstrap = createServerBootstrap();

            log.info("Netty WebSocket Server is starting on port: {}", port);
            // 绑定端口并启动服务器，阻塞直到启动完成
            channelFuture = bootstrap.bind(port).sync();
            log.info("Netty WebSocket Server started successfully on port: {}", port);

            // 添加关闭监听器
            channelFuture.channel().closeFuture().addListener(future -> {
                if (future.isSuccess()) {
                    log.info("Server channel closed successfully");
                } else {
                    log.error("Server channel closed with error", future.cause());
                }
            });

        } catch (InterruptedException e) {
            // 恢复中断状态
            Thread.currentThread().interrupt();
            log.error("Netty WebSocket Server start failed!", e);
            stop();
            throw new ApiException(ResultCode.NETTY_SERVER_START_FAILED);
        }
    }

    /**
     * 验证配置参数
     */
    private boolean validateConfiguration() {
        if (port <= 0 || port > 65535) {
            log.error("Invalid port number: {}", port);
            return false;
        }

        if (bossThreads <= 0) {
            log.error("Invalid boss threads count: {}", bossThreads);
            return false;
        }

        if (workerThreads < 0) {
            log.error("Invalid worker threads count: {}", workerThreads);
            return false;
        }

        if (soBacklog <= 0) {
            log.error("Invalid SO_BACKLOG value: {}", soBacklog);
            return false;
        }

        return true;
    }

    /**
     * 创建服务器启动配置
     */
    private ServerBootstrap createServerBootstrap() {
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                // NIO Sockets
                .channel(NioServerSocketChannel.class)
                // TCP连接队列大小
                .option(ChannelOption.SO_BACKLOG, soBacklog)
                // 允许地址重用
                .option(ChannelOption.SO_REUSEADDR, true)
                .handler(new LoggingHandler(LogLevel.INFO))
                // WorkerGroup的处理链
                .childHandler(webSocketChannelInitializer)
                // 保持连接
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                // 禁用 Nagle 算法，适用于低延迟场景
                .childOption(ChannelOption.TCP_NODELAY, true)
                // 显式使用池化分配器
                .childOption(ChannelOption.ALLOCATOR, PooledByteBufAllocator.DEFAULT)
                // 设置接收缓冲区大小
                .childOption(ChannelOption.SO_RCVBUF, 65536)
                // 设置发送缓冲区大小
                .childOption(ChannelOption.SO_SNDBUF, 65536);

        return bootstrap;
    }

    @PreDestroy
    public void stop() {
        if (!stopping.compareAndSet(false, true)) {
            log.warn("Netty WebSocket Server is already stopping");
            return;
        }

        log.info("Shutting down Netty WebSocket Server...");

        try {
            // 首先关闭服务器channel，停止接受新连接
            if (channelFuture != null && channelFuture.channel().isOpen()) {
                log.info("Closing server channel...");
                channelFuture.channel().close().syncUninterruptibly();
                log.info("Server channel closed.");
            }
        } catch (Exception e) {
            log.error("Error closing server channel", e);
        }

        // 优雅关闭EventLoopGroup
        shutdownEventLoopGroups();

        log.info("Netty WebSocket Server shut down gracefully.");
        started.set(false);
        stopping.set(false);
    }

    /**
     * 优雅关闭EventLoopGroup
     */
    private void shutdownEventLoopGroups() {
        try {
            if (bossGroup != null && !bossGroup.isShuttingDown()) {
                log.info("Shutting down BossGroup...");
                if (!bossGroup.shutdownGracefully(2, 5, TimeUnit.SECONDS).syncUninterruptibly().isSuccess()) {
                    log.warn("BossGroup shutdown timed out");
                } else {
                    log.info("BossGroup shut down successfully.");
                }
            }
        } catch (Exception e) {
            log.error("Error shutting down BossGroup", e);
        }

        try {
            if (workerGroup != null && !workerGroup.isShuttingDown()) {
                log.info("Shutting down WorkerGroup...");
                if (!workerGroup.shutdownGracefully(2, 10, TimeUnit.SECONDS).syncUninterruptibly().isSuccess()) {
                    log.warn("WorkerGroup shutdown timed out");
                } else {
                    log.info("WorkerGroup shut down successfully.");
                }
            }
        } catch (Exception e) {
            log.error("Error shutting down WorkerGroup", e);
        }
    }

    /**
     * 检查服务器是否正在运行
     */
    public boolean isRunning() {
        return started.get() && !stopping.get() &&
                channelFuture != null && channelFuture.channel().isActive();
    }
}
