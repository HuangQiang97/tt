package tiktoc.comet.room;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 房间基本定义，live_room, video_room等都继承自该类
 * 完成channel加入、删除，获取room在线人数，向room广播消息
 *
 * @author huangqiang 2025/4/30 下午4:07
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Data
public abstract class Room<T> {
    protected final String roomId;
    // 保存当前房间的全部channel，key=platformKey,value=MessageChannel
    protected final ConcurrentMap<String, MessageChannel> channels;
    // 全部server在当前room的人数
    private final AtomicInteger globalOnlineCount;
    // 本地serve在当前room的人数，
    private final AtomicInteger localOnlineCount;
    // 是否空闲
    protected boolean dropped;

    protected Room(String roomId) {
        if (roomId == null || roomId.isEmpty()) {
            log.warn("Invalid room ID: {}", roomId);
            throw new ApiException(ResultCode.EMPTY_ROOM_ID);
        }
        this.roomId = roomId;
        this.dropped = false;
        this.localOnlineCount = new AtomicInteger(0);
        this.globalOnlineCount = new AtomicInteger(0);
        this.channels = new ConcurrentHashMap<>();
    }

    /**
     * 将channel放入房间
     */
    public boolean put(String platformKey, MessageChannel channel) {
        if (channel == null || !channel.isActive() || Strings.isBlank(platformKey)) {
            log.warn("Attempted to put a null channel into room {}", roomId);
            return false;
        }
        if (dropped) {
            log.warn("Room {} is dropped, cannot put channel ", roomId);
            return false;
        }
        // 重新上线，关闭原本的channel
        MessageChannel oldChanel = channels.put(platformKey, channel);
        if (oldChanel != null && oldChanel.isActive() && !oldChanel.equals(channel)) {
            log.warn("Member {} logged in on a new channel {}, closing previous channel {}", platformKey, channel, oldChanel);
            oldChanel.close();
        }
        // 递增在线人数
        localOnlineCount.incrementAndGet();
        log.info("Channel {} put into room {}. Online count: {}", channel, roomId, localOnlineCount);
        return true;
    }

    /**
     * 用户离开房间
     *
     * @return 删除成功且房间是否变为dropped状态
     */
    public boolean delete(MessageChannel channel) {
        if (channel == null || Strings.isBlank(channel.getPlatformKey())) {
            log.warn("Attempted to delete a null channel from room {}", roomId);
            return false;
        }
        String platformKey = channel.getPlatformKey();
        // 删除channel
        if (channels.remove(platformKey, channel)) {
            // 更新在线人数和房间有效状态
            boolean becomeDropped = localOnlineCount.decrementAndGet() == 0;
            if (becomeDropped) {
                dropped = true;
            }
            log.info("Channel {} deleted from room {}. Online count: {}. Dropped: {}", channel.getIPAddress(), roomId, localOnlineCount, dropped);
            return becomeDropped;
        }
        return false;
    }

    /**
     * 删除房间
     */
    public void close() {
        dropped = true;
        log.info("Room {} closed.", roomId);
        // 关闭全部channel
        for (MessageChannel channel : channels.values()) {
            channel.close();
        }
        channels.clear();
        localOnlineCount.set(0);
        globalOnlineCount.set(0);
        log.info("All channel closed for room {}.", roomId);
    }


    /**
     * 向房间下全部channel推动消息
     */
    public void pushToRoom(List<T> payloads) {
        if (payloads == null || payloads.isEmpty()) {
            return;
        }
        if (dropped) {
            log.warn("Skipping push to dropped room {}", roomId);
            return;
        }
        push(payloads);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Room<?> room)) return false;
        return dropped == room.dropped &&
                Objects.equals(roomId, room.roomId) &&
                localOnlineCount.intValue() == room.localOnlineCount.intValue() &&
                globalOnlineCount.intValue() == room.globalOnlineCount.intValue() &&
                Objects.equals(channels, room.channels);
    }

    @Override
    public int hashCode() {
        return Objects.hash(roomId, dropped, localOnlineCount, globalOnlineCount, channels);
    }


    /**
     * 向房间内的全部channel推送消息
     */
    abstract void push(List<T> payloads);
}