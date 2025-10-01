package tiktoc.comet.channel;

import io.netty.buffer.ByteBuf;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.ChannelGroupFuture;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.util.concurrent.DefaultEventExecutor;
import io.netty.util.concurrent.EventExecutor;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 对 netty ChannelGroup 的封装
 */
@Slf4j
public class MessageChannelGroup {
    // 用于向当前room下全部channel推送消息的异步线程
    private static final EventExecutor groupExecutor = new DefaultEventExecutor();
    // 当前room类全部用户channel构成的group，用于广播消息
    public final ChannelGroup channelGroup;
    // 标记是否已关闭，防止重复操作
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public MessageChannelGroup() {
        this.channelGroup = new DefaultChannelGroup(groupExecutor);
    }

    /**
     * 添加channel到组中
     */
    public boolean add(MessageChannel channel) {
        if (closed.get()) {
            log.warn("Cannot add channel to closed group");
            return false;
        }
        if (channel == null || !channel.isActive()) {
            log.warn("Cannot add null or inactive channel to group");
            return false;
        }
        boolean added = channelGroup.add(channel.getNettyChannel());
        if (added) {
            log.debug("Added channel {} to group, total channels: {}",
                    channel.getIPAddress(), channelGroup.size());
        }
        return added;
    }

    /**
     * 从组中移除channel
     */
    public boolean remove(MessageChannel channel) {
        if (channel == null) {
            return false;
        }
        boolean removed = channelGroup.remove(channel.getNettyChannel());
        if (removed) {
            log.debug("Removed channel {} from group, remaining channels: {}",
                    channel.getIPAddress(), channelGroup.size());
        }
        return removed;
    }

    /**
     * 向组中所有channel广播消息
     */
    public ChannelGroupFuture writeAndFlush(ByteBuf payload) {
        if (closed.get()) {
            log.warn("Cannot write to closed group, releasing payload");
            if (payload.refCnt() > 0) {
                payload.release();
            }
            return null;
        }

        if (channelGroup.isEmpty()) {
            log.debug("No channels in group to write to, releasing payload");
            if (payload.refCnt() > 0) {
                payload.release();
            }
            return null;
        }

        log.debug("Broadcasting message to {} channels", channelGroup.size());
        ChannelGroupFuture future = channelGroup.writeAndFlush(payload);

        // 添加异步监听器处理写入结果
        future.addListener(f -> {
            if (!f.isSuccess()) {
                log.error("Failed to broadcast message to group", f.cause());
            } else {
                log.debug("Successfully broadcasted message to group");
            }
        });

        return future;
    }

    /**
     * 获取当前组中的channel数量
     */
    public int size() {
        return channelGroup.size();
    }

    /**
     * 检查组是否为空
     */
    public boolean isEmpty() {
        return channelGroup.isEmpty();
    }

    /**
     * 关闭组和所有channel
     */
    public void close() {
        if (closed.compareAndSet(false, true)) {
            log.info("Closing channel group with {} channels", channelGroup.size());
            channelGroup.close().addListener(future -> {
                if (future.isSuccess()) {
                    log.info("Successfully closed channel group");
                } else {
                    log.error("Failed to close channel group", future.cause());
                }
            });
        }
    }

    /**
     * 检查组是否已关闭
     */
    public boolean isClosed() {
        return closed.get();
    }
}
