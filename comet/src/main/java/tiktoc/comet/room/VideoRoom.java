package tiktoc.comet.room;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.comet.channel.RoomMessageChannel;
import tiktoc.common.dto.message.BroadcastVideoRoomPayload;
import tiktoc.common.util.KryoSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * 视频room消息推送
 *
 * @author huangqiang 2025/4/28 下午9:38
 * @version 1.0
 * @since 1.0
 */

@Slf4j
public class VideoRoom extends Room<BroadcastVideoRoomPayload> {


    public VideoRoom(String roomId) {
        super(roomId);
    }

    /**
     * 视频消息由于用户观看时点不同，可能只需要向部分用户遍历发送，不能通过ChannelGroup广播
     */
    @Override
    void push(List<BroadcastVideoRoomPayload> payloads) {
        // 序列化
        List<ByteBuf> bytePayloads = new ArrayList<>(payloads.size());
        try {
            for (BroadcastVideoRoomPayload payload : payloads) {
                bytePayloads.add(Unpooled.wrappedBuffer(KryoSerializer.serialize(payload)));
            }

            for (MessageChannel channel : channels.values()) {
                if (!(channel instanceof RoomMessageChannel roomMessageChannel)) {
                    log.warn("Channel {} is not a RoomMessageChannel, skipping", channel);
                    continue;
                }
                if (!roomMessageChannel.isActive()) {
                    continue;
                }
                for (int i = 0; i < payloads.size(); i += 1) {
                    BroadcastVideoRoomPayload payload = payloads.get(i);
                    // 只有用户观看时点在消息原本发送时点10s类才向用户推送
                    if (roomMessageChannel.needPush(payload.getSendAt())) {
                        // 每个channel写入时需要retain，因为writeAndFlush会释放ByteBuf
                        roomMessageChannel.writeAndFlush(bytePayloads.get(i).retainedDuplicate());
                    }
                }
            }
        } finally {
            // 确保所有ByteBuf都被释放
            for (ByteBuf byteBuf : bytePayloads) {
                if (byteBuf.refCnt() > 0) {
                    byteBuf.release();
                }
            }
        }
    }

}
