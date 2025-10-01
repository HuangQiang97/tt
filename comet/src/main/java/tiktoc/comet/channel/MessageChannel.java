package tiktoc.comet.channel;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * message_channel，为对netty channel的包装，
 * 添加该连接对应的成员、平台key、IP地址、ip地址、netty-channel
 *
 * @author huangqiang 2025/4/28 下午10:05
 * @version 1.0
 * @since 1.0
 */
@Getter
@Slf4j
public class MessageChannel {
    // 成员ID
    private final String memberId;
    // 平台key，支持一个用户多平台在线
    private final String platformKey;
    private final Channel nettyChannel;
    private final String iPAddress;
    // 标记channel是否已关闭
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public MessageChannel(String memberId, String platformKey, Channel nettyChannel) {
        this.memberId = memberId;
        this.platformKey = platformKey;
        this.nettyChannel = nettyChannel;
        this.iPAddress = extractIPFromNetty();

        // 添加channel关闭监听器
        if (nettyChannel != null) {
            nettyChannel.closeFuture().addListener(future -> {
                closed.set(true);
                log.debug("Channel closed for member: {}-{}", memberId, platformKey);
            });
        }
    }

    /**
     * netty连接是否活跃
     */
    public boolean isActive() {
        return nettyChannel != null && nettyChannel.isActive() && !closed.get();
    }

    /**
     * 向netty连接写入数据
     */
    public ChannelFuture writeAndFlush(ByteBuf payload) {
        if (!isActive()) {
            log.warn("Cannot write to inactive channel for member: {}-{}, releasing payload",
                    memberId, platformKey);
            if (payload.refCnt() > 0) {
                payload.release();
            }
            return null;
        }

        log.debug("Writing message to channel for member: {}-{}", memberId, platformKey);
        ChannelFuture future = nettyChannel.writeAndFlush(payload);

        // 添加异步监听器处理写入结果
        future.addListener(f -> {
            if (!f.isSuccess()) {
                log.error("Failed to write message to channel for member: {}-{}",
                        memberId, platformKey, f.cause());
            } else {
                log.debug("Successfully wrote message to channel for member: {}-{}",
                        memberId, platformKey);
            }
        });

        return future;
    }

    // equals、hashCode只使用不变字段
    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        MessageChannel that = (MessageChannel) o;
        return Objects.equals(memberId, that.memberId)
                && Objects.equals(platformKey, that.platformKey)
                && Objects.equals(iPAddress, that.iPAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(memberId, platformKey, iPAddress);
    }

    /**
     * 关闭netty 连接
     */
    public void close() {
        if (closed.compareAndSet(false, true)) {
            log.info("Closing channel for member: {}-{}", memberId, platformKey);
            if (this.nettyChannel != null && this.nettyChannel.isActive()) {
                this.nettyChannel.close().addListener(future -> {
                    if (future.isSuccess()) {
                        log.info("Successfully closed channel for member: {}-{}", memberId, platformKey);
                    } else {
                        log.error("Failed to close channel for member: {}-{}",
                                memberId, platformKey, future.cause());
                    }
                });
            } else {
                log.info("Channel already inactive for member: {}-{}", memberId, platformKey);
            }
        }
    }

    /**
     * 检查channel是否已关闭
     */
    public boolean isClosed() {
        return closed.get();
    }

    /**
     * 从netty获得ip信息
     */
    private String extractIPFromNetty() {
        if (nettyChannel == null) {
            return "";
        }
        SocketAddress address = nettyChannel.remoteAddress();
        if (address instanceof InetSocketAddress inetSocketAddress) {
            String remoteIp = inetSocketAddress.getHostString();
            int remotePort = inetSocketAddress.getPort();
            return remoteIp + ":" + remotePort;
        }
        log.warn("Could not determine IP address for channel: {}", nettyChannel);
        return address != null ? address.toString() : "";
    }

    @Override
    public String toString() {
        return String.format("MessageChannel{memberId='%s', platformKey='%s', ipAddress='%s', active=%s}",
                memberId, platformKey, iPAddress, isActive());
    }
}