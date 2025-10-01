package tiktoc.comet.room;

import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.comet.channel.MessageChannelGroup;
import tiktoc.common.dto.message.BroadcastLiveRoomPayload;
import tiktoc.common.util.KryoSerializer;

import java.util.List;
import java.util.Objects;

/**
 * 直播room定义
 *
 * @author huangqiang 2025/4/30 下午4:04
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class LiveRoom extends Room<BroadcastLiveRoomPayload> {
    // 当前room类全部用户channel构成的group，用于广播消息
    public final MessageChannelGroup channelGroup;

    public LiveRoom(String roomId) {
        super(roomId);
        this.channelGroup = new MessageChannelGroup();
    }

    /**
     * 将channel放入房间，在原本的Room上，还需要将channel加入到ChannelGroup中，
     * 直播消息全体用户都应该收到，利用group向该房间的全部channel广播消息
     * 视频消息由于用户观看时点不同，可能只需要向部分用户发送，不能通过ChannelGroup广播
     */
    @Override
    public boolean put(String platformKey, MessageChannel channel) {
        boolean success = super.put(platformKey, channel);
        if (success) {
            boolean added = channelGroup.add(channel);
            if (!added) {
                log.warn("Failed to add channel to group after successful room put");
            }
        }
        return success;
    }

    @Override
    public boolean delete(MessageChannel channel) {
        // 先从group中删除channel
        channelGroup.remove(channel);
        // 然后调用父类方法删除
        return super.delete(channel);
    }

    @Override
    public void close() {
        super.close();
        // 关闭group
        channelGroup.close();
    }

    @Override
    void push(List<BroadcastLiveRoomPayload> payloads) {
        if (payloads == null || payloads.isEmpty()) {
            log.warn("Cannot push null or empty payloads to live room {}", roomId);
            return;
        }

        if (channelGroup.isEmpty()) {
            log.debug("No channels in live room {} to push to", roomId);
            return;
        }

        // 直接group广播消息
        try {
            channelGroup.writeAndFlush(Unpooled.wrappedBuffer(KryoSerializer.serialize(payloads)));
            log.debug("Pushed {} payloads to {} channels in live room {}",
                    payloads.size(), channelGroup.size(), roomId);
        } catch (Exception e) {
            log.error("Failed to push payloads to live room {}", roomId, e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LiveRoom liveRoom)) return false;
        if (!super.equals(o)) return false;
        return Objects.equals(channelGroup, liveRoom.channelGroup);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), channelGroup);
    }
}