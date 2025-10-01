package tiktoc.comet.bucket;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.comet.channel.MessageChannelGroup;
import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.common.util.KryoSerializer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户连接bucket，用于广播消息和私信推送
 */
@Slf4j
public class MemberBucket {

    // 当前全部用户channel构成的group，用于广播消息
    public final MessageChannelGroup channelGroup;
    // 保存当前bucket下全部channel的映射关系,key=platformKey,用于私信推送
    private final Map<String, MessageChannel> channelMap;

    public MemberBucket() {
        this.channelMap = new ConcurrentHashMap<>();
        this.channelGroup = new MessageChannelGroup();
    }

    /**
     * 获取指定key的channel
     */
    public MessageChannel channel(String key) {
        return channelMap.get(key);
    }


    /**
     * 删除一个消息通道
     */
    public void deleteChannel(MessageChannel channel) {
        if (channel == null || Strings.isBlank(channel.getPlatformKey())) {
            log.warn("Attempted to delete null channel or channel with null key");
            return;
        }
        String key = channel.getPlatformKey();
        // map[k].equals(v)时才删除
        // 从channel map和channel group中删除
        if (channelMap.remove(key, channel)) {
            log.info("Removed channel with key: {}", key);
            channelGroup.remove(channel);
        } else {
            log.warn("Channel with key {} not found or already replaced, skipping deletion.", key);
        }
    }


    /**
     * 将用户channel放入bucket
     * 如果已存在同key的channel，则替换原channel并关闭原channel
     */
    public boolean putChannel(String key, MessageChannel channel) {
        if (channel == null || Strings.isBlank(key)) {
            log.warn("Attempted to put null channel or channel with null key");
            return false;
        }
        if (!channel.isActive()) {
            log.warn("Attempted to put inactive channel for key: {}", key);
            return false;
        }

        // 替换并关闭原channel
        MessageChannel oldChannel = channelMap.put(key, channel);
        if (oldChannel != null && oldChannel.isActive() && !oldChannel.equals(channel)) {
            log.info("Closing old channel from channel map for key: {}", key);
            oldChannel.close();
            channelGroup.remove(oldChannel);
        }
        channelGroup.add(channel);
        return true;
    }

    /**
     * 向当前bucket下全部用户广播消息
     */
    public void broadcast(BroadcastReq req) {
        if (req == null || Strings.isBlank(req.getMsg())) {
            log.warn("Cannot broadcast null request.");
            return;
        }
        // 直接序列化req
        ByteBuf rawPayload = Unpooled.wrappedBuffer(KryoSerializer.serialize(req));
        channelGroup.writeAndFlush(rawPayload);
    }

    /**
     * 将消息推送到指定room下全部channel
     */
    public void pushMember(PushMembersReq req) {
        if (req == null || req.getSubKeys() == null || Strings.isBlank(req.getMsg())) {
            log.warn("Consumed null request.");
            return;
        }
        ByteBuf rawPayload = Unpooled.wrappedBuffer(KryoSerializer.serialize(req));
        try {
            for (String key : req.getSubKeys()) {
                MessageChannel channel = channelMap.get(key);
                if (channel == null || !channel.isActive()) {
                    continue;
                }
                // 每个channel写入时需要retain，因为writeAndFlush会释放ByteBuf
                channel.writeAndFlush(rawPayload.retainedDuplicate());
            }
        } finally {
            // 确保原始ByteBuf被释放
            rawPayload.release();
        }
    }

}
