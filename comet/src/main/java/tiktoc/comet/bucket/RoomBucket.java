package tiktoc.comet.bucket;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.comet.config.BucketConfig;
import tiktoc.comet.room.Room;
import tiktoc.common.component.ChannelProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 管理房间Bucket抽象类
 * 用于添加/删除连接，发送消息和定时清理非活跃连接
 *
 * @param <T>        MessageChannel中的消息负载类型
 * @param <R>        Room的类型
 * @param <BatchReq> 批量广播请求的类型
 */
@Slf4j
public abstract class RoomBucket<T, R extends Room<T>, BatchReq> {

    // 清理线程池，用于定时清理非活跃channel
    private static final ScheduledExecutorService CLEANUP_SCHEDULER = Executors.newScheduledThreadPool(
            Math.max(1, Runtime.getRuntime().availableProcessors() / 4), r -> {
                Thread t = new Thread(r, "room-bucket-cleaner");
                t.setDaemon(true);
                return t;
            });
    protected final BucketConfig bucketConfig;

    // 保存当前bucket下全部channel的映射关系,key=platformKey
    protected final Map<String, MessageChannel> channelMap;
    // channel所属room映射 platformKey -> roomId
    protected final Map<String, String> roomIdMap;
    // room映射，key=roomId
    protected final Map<String, R> roomMap;

    // 多个消息缓冲队列，每个队列绑定一个携程
    private final List<ArrayBlockingQueue<BatchReq>> msgChanList;
    // 虚拟线程计数器，用于轮询将消息加入某个队列
    private final AtomicInteger routinesIndex;

    // 从req中提取roomId和payload
    private final Function<BatchReq, String> roomIdExtractor;
    private final Function<BatchReq, List<T>> payloadListExtractor;

    // 清理非活跃连接
    private final String cleanRoutineName;
    @Getter
    private ScheduledFuture<?> cleanupFuture;


    public RoomBucket(BucketConfig bucketConfig, String cleanRoutineName, Function<BatchReq, String> roomIdExtractor, Function<BatchReq, List<T>> payloadListExtractor) {
        this.bucketConfig = bucketConfig;
        this.cleanRoutineName = cleanRoutineName;
        this.roomMap = new ConcurrentHashMap<>();
        this.msgChanList = new ArrayList<>(bucketConfig.routineSize);
        this.routinesIndex = new AtomicInteger(0);
        this.roomIdExtractor = roomIdExtractor;
        this.payloadListExtractor = payloadListExtractor;
        this.channelMap = new ConcurrentHashMap<>();
        this.roomIdMap = new ConcurrentHashMap<>();

        // 初始化多个消息缓冲队列和对应的携程处理器
        for (int i = 0; i < bucketConfig.routineSize; ++i) {
            this.msgChanList.add(new ArrayBlockingQueue<>(bucketConfig.msgChanCap));
            Consumer<BatchReq> chanConsumer = this::consume;
            ChannelProcessor<BatchReq> channelProcessor = new ChannelProcessor<>(this.msgChanList.get(i),
                    chanConsumer, cleanRoutineName + ":" + i);
            channelProcessor.start();
        }
        // startCleanupTask();
    }

    /**
     * 获取指定key的channel
     */
    public MessageChannel channel(String key) {
        return channelMap.get(key);
    }


    /**
     * 用于上报更新全局room在线人数
     */
    public Map<String, Integer> roomsCount() {
        return roomMap.values().stream()
                .filter(room -> room.getLocalOnlineCount().intValue() > 0)
                .collect(Collectors.toMap(Room::getRoomId, room -> room.getLocalOnlineCount().intValue()));
    }

    /**
     * 定时任务移除非活跃channel
     */
    private void startCleanupTask() {
        if (bucketConfig.cleanupIntervalMs <= 0) {
            return;
        }
        this.cleanupFuture = CLEANUP_SCHEDULER.scheduleAtFixedRate(() -> {
            int removed = 0;
            int scanned = 0;
            try {
                for (Map.Entry<String, MessageChannel> entry : channelMap.entrySet()) {
                    if (scanned >= bucketConfig.cleanupScanLimit) {
                        break;
                    }
                    scanned++;
                    MessageChannel ch = entry.getValue();
                    if (ch == null || !ch.isActive()) {
                        deleteChannel(ch);
                        removed++;
                    }
                }
                if (removed > 0) {
                    log.info("[Cleanup] {} removed {} inactive channels (scanned={})", cleanRoutineName, removed, scanned);
                }
            } catch (Exception e) {
                log.warn("[Cleanup] {} error: {}", cleanRoutineName, e, e);
            }
        }, bucketConfig.cleanupIntervalMs, bucketConfig.cleanupIntervalMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 删除一个消息通道
     */
    public void deleteChannel(MessageChannel channel) {
        if (channel == null || channel.getPlatformKey() == null) {
            log.warn("Attempted to delete null channel or channel with null key");
            return;
        }
        String platformKey = channel.getPlatformKey();
        // map[k].equals(v)时才删除
        if (channelMap.remove(platformKey, channel)) {
            log.info("Removed channel with key: {}", platformKey);
            deleteFromRoom(channel);
        } else {
            log.warn("Channel with key {} not found or already replaced, skipping deletion.", platformKey);
        }
    }


    /**
     * 从room删除channel或者从ChannelGroup中删除channel
     */
    protected void deleteFromRoom(MessageChannel channel) {
        if (channel == null) {
            return;
        }
        String platformKey = channel.getPlatformKey();
        if (platformKey == null) {
            return;
        }
        String roomId = roomIdMap.remove(platformKey);
        if (roomId == null) {
            return;
        }
        R room = roomMap.get(roomId);
        if (room != null) {
            if (room.delete(channel)) {
                // 房间被标记dropped
                deleteRoom(room);
            }
        }
    }

    /**
     * 将用户channel放入bucket；如果存在旧channel且不同则关闭旧channel
     *
     * @return 是否成功放入
     */
    private boolean putToMap(String key, MessageChannel channel) {
        if (key == null || channel == null) {
            log.warn("Cannot put null key or channel to map");
            return false;
        }

        MessageChannel oldChannel = channelMap.put(key, channel);
        if (oldChannel != null && oldChannel.isActive() && !oldChannel.equals(channel)) {
            log.info("Replacing and closing old channel key={}", key);
            oldChannel.close();
            deleteFromRoom(oldChannel);
        }
        return true;
    }

    /**
     * 将用户channel加入目标房间
     */
    public void putChannel(String roomId, MessageChannel channel) {
        if (Strings.isBlank(roomId) || channel == null || !channel.isActive()) {
            log.warn("Attempted to put null/inactive channel or blank roomId");
            return;
        }
        String platformKey = channel.getPlatformKey();
        if (Strings.isBlank(platformKey)) {
            log.warn("Channel platformKey is blank, cannot put to bucket");
            return;
        }

        if (!putToMap(platformKey, channel)) {
            log.warn("Failed to put channel to bucket map, platformKey={}", platformKey);
            return;
        }

        R room = roomMap.computeIfAbsent(roomId, this::createRoom);
        if (!room.put(platformKey, channel)) {
            log.error("Failed to put channel key={} into room {}", platformKey, roomId);
            // 从bucket中移除
            deleteChannel(channel);
            return;
        }
        roomIdMap.put(platformKey, roomId);
    }


    /**
     * 获取room
     */
    public R room(String roomId) {
        return roomMap.get(roomId);
    }

    /**
     * 当房间下用户数归零，删除房间
     */
    public void deleteRoom(R room) {
        if (room == null || room.getRoomId() == null) {
            return;
        }
        // 仅当房间内本地人数为0时才删除
        if (room.getLocalOnlineCount().get() == 0) {
            // 从roomMap删除
            if (roomMap.remove(room.getRoomId(), room)) {
                log.info("Deleted room with ID: {}", room.getRoomId());
                // 关闭全部channel和group
                room.close();
            } else {
                log.warn("Room with ID {} not found or already replaced, skipping deletion.", room.getRoomId());
            }
        }
    }

    /**
     * 向当前bucket下全部目标room下用户广播消息
     */
    public void broadcastRoom(BatchReq req) {
        if (req == null) {
            log.warn("Cannot broadcast null request");
            return;
        }
        String roomId = roomIdExtractor.apply(req);
        List<T> payloadList = payloadListExtractor.apply(req);
        if (roomId == null || payloadList == null || payloadList.isEmpty()) {
            log.warn("Cannot broadcast, invalid payload or roomId null (roomId={})", roomId);
            return;
        }
        // Atomic round-robin
        int index = (routinesIndex.incrementAndGet() & Integer.MAX_VALUE) % bucketConfig.routineSize;
        // 满则丢弃
        boolean offered = msgChanList.get(index).offer(req);
        if (!offered) {
            log.warn("Routine queue {} full, drop broadcast room {}", index, roomId);
        }
    }

    /**
     * 更新全局room在线人数
     */
    public void updateGlobalRoomOnlineCount(Map<String, Integer> newGlobalOnlineCount) {
        for (Map.Entry<String, R> roomEntry : roomMap.entrySet()) {
            String roomId = roomEntry.getKey();
            R room = roomEntry.getValue();
            room.getGlobalOnlineCount().set(newGlobalOnlineCount.getOrDefault(roomId, 0));
        }
        log.info("Updated global online count for all rooms: {}", newGlobalOnlineCount);
    }

    /**
     * 将消息推送到指定room下全部channel，消费broadcastRoom放入队列的消息
     */
    private void consume(BatchReq req) {
        if (req == null) {
            log.warn("Consumed null request");
            return;
        }
        String roomId = roomIdExtractor.apply(req);
        List<T> payloadList = payloadListExtractor.apply(req);
        if (roomId == null || payloadList == null || payloadList.isEmpty()) {
            log.warn("Consumed invalid request roomId={} payloadEmpty? {}", roomId, (payloadList == null || payloadList.isEmpty()));
            return;
        }
        R room = room(roomId);
        if (room != null) {
            try {
                room.pushToRoom(payloadList);
            } catch (Exception e) {
                log.error("Error pushing message to room {}: {}", roomId, e.getMessage(), e);
            }
        } else {
            log.warn("Room {} not found for broadcast consumption", roomId);
        }
    }


    /**
     * 通过channel key获取其所在房间的全局在线人数
     */
    public int roomGlobalOnlineCountByChannel(String platformKey) {
        String roomId = roomIdMap.get(platformKey);
        if (roomId == null) {
            return 0;
        }
        R room = room(roomId);
        return room == null ? 0 : room.getGlobalOnlineCount().get();
    }

    /**
     * 创建新房间
     */
    protected abstract R createRoom(String roomId);

}
