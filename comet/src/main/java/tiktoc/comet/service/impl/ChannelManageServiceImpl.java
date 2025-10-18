package tiktoc.comet.service.impl;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tiktoc.comet.bucket.LiveRoomBucket;
import tiktoc.comet.bucket.MemberBucket;
import tiktoc.comet.bucket.VideoRoomBucket;
import tiktoc.comet.channel.MessageChannel;
import tiktoc.comet.channel.RoomMessageChannel;
import tiktoc.comet.service.ChannelCacheService;
import tiktoc.comet.service.ChannelManageService;
import tiktoc.comet.service.CometService;
import tiktoc.common.api.HeartBeatService;
import tiktoc.common.constant.NettyAttributeKey;
import tiktoc.common.constant.RoomCtlType;
import tiktoc.common.constant.RoomType;
import tiktoc.common.dto.member.HeartBeatDto;
import tiktoc.common.dto.message.RoomCtlReq;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 与netty channel交互，为channel绑定信息
 *
 * @author huangqiang 2025/5/1 下午8:21
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class ChannelManageServiceImpl implements DisposableBean, ChannelManageService {

    private final CometService cometService;
    private final ChannelCacheService channelCacheService;
    // netty写入读取任务
    private final ExecutorService executor;
    private final AtomicBoolean shutdownInitiated = new AtomicBoolean(false);

    @DubboReference(check = false, timeout = 3000)
    HeartBeatService heartBeatService;

    @Value("${spring.cloud.nacos.discovery.metadata.nacos.instanceId}")
    private String instanceId;

    @Autowired
    public ChannelManageServiceImpl(CometService cometService, ChannelCacheService channelCacheService) {
        this.cometService = cometService;
        this.channelCacheService = channelCacheService;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("ChannelManageService initialized with instanceId: {}", instanceId);
    }

    /**
     * 安全获取memberId，处理null情况
     */
    private String getMemberId(Channel channel) {
        if (channel == null) {
            log.warn("Attempted to get memberId from null channel");
            return "";
        }
        try {
            Object memberId = channel.attr(NettyAttributeKey.MEMBER_ID).get();
            return Objects.toString(memberId, "");
        } catch (Exception e) {
            log.warn("Error getting memberId from channel", e);
            return "";
        }
    }

    /**
     * 安全获取platformKey，处理null情况
     */
    private String getPlatformKey(Channel channel) {
        if (channel == null) {
            log.warn("Attempted to get platformKey from null channel");
            return "";
        }
        try {
            Object platformKey = channel.attr(NettyAttributeKey.PLATFORM_KEY).get();
            return Objects.toString(platformKey, "");
        } catch (Exception e) {
            log.warn("Error getting platformKey from channel", e);
            return "";
        }
    }

    /**
     * 获取用户的netty channel
     */
    private Channel getMemberNettyChannel(String platformKey) {
        if (!StringUtils.hasText(platformKey)) {
            log.warn("Cannot get netty channel for empty platformKey");
            return null;
        }

        try {
            MessageChannel mc = cometService.hashMemberBucket(platformKey).channel(platformKey);
            return mc != null ? mc.getNettyChannel() : null;
        } catch (Exception e) {
            log.error("Error getting member netty channel for platformKey: {}", platformKey, e);
            return null;
        }
    }

    /**
     * 提交异步任务(虚拟线程池)，避免重复 new 虚拟线程及错误 start 调用
     */
    private CompletableFuture<Void> dispatch(Runnable task) {
        if (shutdownInitiated.get()) {
            log.warn("Cannot dispatch task, service is shutting down");
            return CompletableFuture.completedFuture(null);
        }

        return CompletableFuture.runAsync(() -> {
            try {
                task.run();
            } catch (Exception e) {
                log.error("Channel operation failed", e);
                throw e;
            }
        }, executor);
    }

    /**
     * 验证channel属性
     */
    private boolean validateChannelAttributes(String memberId, String platformKey, String operation) {
        if (!StringUtils.hasText(memberId) || !StringUtils.hasText(platformKey)) {
            log.warn("{} failed - missing attributes: memberId={}, platformKey={}",
                    operation, memberId, platformKey);
            return false;
        }
        return true;
    }

    /**
     * 认证完成将用户信息放入channel ctx
     */
    @Override
    public void setChannelAttr(ChannelHandlerContext ctx, String memberId, String platformKey) {
        if (ctx == null || ctx.channel() == null) {
            log.error("Cannot set attributes on null context or channel");
            return;
        }

        if (!validateChannelAttributes(memberId, platformKey, "setChannelAttr")) {
            return;
        }

        try {
            ctx.channel().attr(NettyAttributeKey.MEMBER_ID).set(memberId);
            ctx.channel().attr(NettyAttributeKey.PLATFORM_KEY).set(platformKey);
            log.debug("Set channel attributes: memberId={}, platformKey={}", memberId, platformKey);
        } catch (Exception e) {
            log.error("Error setting channel attributes for member {} platform {}", memberId, platformKey, e);
        }
    }

    /**
     * netty建立连接时触发
     */
    @Override
    public void enterConnect(Channel channel) {
        if (channel == null || !channel.isActive()) {
            log.warn("enterConnect called with null or inactive channel");
            return;
        }

        dispatch(() -> {
            String memberId = getMemberId(channel);
            String platformKey = getPlatformKey(channel);

            if (!validateChannelAttributes(memberId, platformKey, "enterConnect")) {
                return;
            }

            log.info("Processing channel connection for member {} on platform {}", memberId, platformKey);

            try {
                // 加入用户连接bucket和广播bucket，用于接受私信和广播数据
                boolean memberBucketSuccess = enterMemberBucket(memberId, platformKey, channel);
                if (!memberBucketSuccess) {
                    log.error("Failed to add member to bucket, aborting connection setup");
                    return;
                }

                // 初始化心跳和comet连接信息
                channelCacheService.whenEnter(memberId, platformKey, instanceId);

                // 异步初始化心跳
                initHeartbeatAsync(memberId, platformKey);

                log.info("Successfully processed channel connection for member {} on platform {}", memberId, platformKey);

            } catch (Exception e) {
                log.error("Error during channel connection setup for member {} platform {}", memberId, platformKey, e);
                // 清理部分完成的操作
                cleanupFailedConnection(memberId, platformKey, channel);
            }
        });
    }

    /**
     * 清理失败的连接设置
     */
    private void cleanupFailedConnection(String memberId, String platformKey, Channel channel) {
        try {
            if (StringUtils.hasText(memberId) && StringUtils.hasText(platformKey)) {
                channelCacheService.whenExit(memberId, platformKey);
                exitMemberBucket(memberId, platformKey, channel);
            }
        } catch (Exception e) {
            log.error("Error during connection cleanup", e);
        }
    }

    /**
     * 加入用户连接bucket，用于接受私信和广播数据
     */
    private boolean enterMemberBucket(String memberId, String platformKey, Channel nettyChannel) {
        try {
            MemberBucket memberBucket = cometService.hashMemberBucket(platformKey);
            MessageChannel memberChannel = new MessageChannel(memberId, platformKey, nettyChannel);

            boolean success = memberBucket.putChannel(platformKey, memberChannel);
            if (success) {
                log.debug("Successfully added member {} to bucket", memberId);
            } else {
                log.warn("Failed to put member channel into bucket for memberId: {}, platformKey: {}", memberId, platformKey);
            }
            return success;
        } catch (Exception e) {
            log.error("Error adding member to bucket: memberId={}, platformKey={}", memberId, platformKey, e);
            return false;
        }
    }

    /**
     * 异步初始化心跳定时检查任务
     */
    private void initHeartbeatAsync(String memberId, String platformKey) {
        CompletableFuture.runAsync(() -> {
            try {
                initHeartbeat(memberId, platformKey);
            } catch (Exception e) {
                log.error("Error initializing heartbeat for member {} platform {}", memberId, platformKey, e);
            }
        }, executor);
    }

    /**
     * 建立连接时，初始化心跳定时检查任务
     */
    private void initHeartbeat(String memberId, String platformKey) {
        if (heartBeatService == null) {
            log.warn("HeartBeatService is not available, skipping heartbeat initialization");
            return;
        }

        try {
            HeartBeatDto heartBeatDto = new HeartBeatDto(instanceId, memberId, platformKey);
            // 远程调用触发心跳超时检测
            heartBeatService.addHeartBeat(heartBeatDto);
            log.debug("Initialized heartbeat for member {} platform {}", memberId, platformKey);
        } catch (Exception e) {
            log.error("Failed to initialize heartbeat for member {} platform {}", memberId, platformKey, e);
        }
    }

    /**
     * netty断开连接时触发
     */
    @Override
    public void exitConnect(Channel channel) {
        if (channel == null) {
            log.warn("exitConnect called with null channel");
            return;
        }

        dispatch(() -> {
            String memberId = getMemberId(channel);
            String platformKey = getPlatformKey(channel);

            log.info("Processing channel disconnection for member {} on platform {}", memberId, platformKey);

            try {
                if (validateChannelAttributes(memberId, platformKey, "exitConnect")) {
                    // 先获取房间类型以便退出房间
                    RoomType roomType = channelCacheService.getRoomType(memberId, platformKey);
                    if (roomType != null) {
                        switch (roomType) {
                            case LIVE_ROOM_TYPE -> exitLiveRoom(platformKey);
                            case VIDEO_ROOM_TYPE -> exitVideoRoom(platformKey);
                            default -> log.debug("No specific room exit needed for type: {}", roomType);
                        }
                    }

                    // 删除缓存
                    channelCacheService.whenExit(memberId, platformKey);

                    // 从用户连接bucket离开
                    exitMemberBucket(memberId, platformKey, channel);

                    log.info("Successfully processed channel disconnection for member {} on platform {}", memberId, platformKey);
                }
            } catch (Exception e) {
                log.error("Error during channel disconnection for member {} platform {}", memberId, platformKey, e);
            } finally {
                // 清除属性
                try {
                    channel.attr(NettyAttributeKey.MEMBER_ID).set("");
                    channel.attr(NettyAttributeKey.PLATFORM_KEY).set("");
                } catch (Exception e) {
                    log.warn("Error clearing channel attributes", e);
                }
            }
        });
    }

    /**
     * 离开视频房间
     */
    private void exitVideoRoom(String platformKey) {
        try {
            VideoRoomBucket videoRoomBucket = cometService.hashVideoBucket(platformKey);
            MessageChannel messageChannel = videoRoomBucket.channel(platformKey);
            if (messageChannel != null) {
                // 离开房间
                videoRoomBucket.deleteChannel(messageChannel);
                log.debug("Exited video room for platformKey: {}", platformKey);
            } else {
                log.debug("No video room channel found for platformKey: {}", platformKey);
            }
        } catch (Exception e) {
            log.error("Error exiting video room for platformKey: {}", platformKey, e);
        }
    }

    /**
     * 离开直播房间
     */
    private void exitLiveRoom(String platformKey) {
        try {
            LiveRoomBucket liveRoomBucket = cometService.hashLiveBucket(platformKey);
            MessageChannel messageChannel = liveRoomBucket.channel(platformKey);
            if (messageChannel != null) {
                // 删除连接
                liveRoomBucket.deleteChannel(messageChannel);
                log.debug("Exited live room for platformKey: {}", platformKey);
            } else {
                log.debug("No live room channel found for platformKey: {}", platformKey);
            }
        } catch (Exception e) {
            log.error("Error exiting live room for platformKey: {}", platformKey, e);
        }
    }

    /**
     * 从用户连接bucket和广播bucket离开
     */
    private void exitMemberBucket(String memberId, String platformKey, Channel nettyChannel) {
        try {
            MemberBucket memberBucket = cometService.hashMemberBucket(platformKey);
            MessageChannel memberChannel = new MessageChannel(memberId, platformKey, nettyChannel);
            memberBucket.deleteChannel(memberChannel);
            log.debug("Exited member bucket for member {} platform {}", memberId, platformKey);
        } catch (Exception e) {
            log.error("Error exiting member bucket for member {} platform {}", memberId, platformKey, e);
        }
    }

    /**
     * 进入/离开房间
     */
    @Override
    public void channelOps(RoomCtlReq roomCtlReq) {
        if (roomCtlReq == null) {
            log.warn("channelOps received null request");
            return;
        }

        if (!validateRoomCtlRequest(roomCtlReq)) {
            return;
        }

        dispatch(() -> {
            RoomType type = roomCtlReq.getType();
            switch (type) {
                case LIVE_ROOM_TYPE -> handleLiveRoomCtl(roomCtlReq);
                case VIDEO_ROOM_TYPE -> handleVideoRoomCtl(roomCtlReq);
                default -> log.warn("Unsupported room type: {}", type);
            }
        });
    }

    /**
     * 验证房间控制请求
     */
    private boolean validateRoomCtlRequest(RoomCtlReq req) {
        if (req.getType() == null) {
            log.warn("RoomCtlReq has null type: {}", req);
            return false;
        }

        if (!StringUtils.hasText(req.getPlatformKey())) {
            log.warn("RoomCtlReq has empty platformKey: {}", req);
            return false;
        }

        if (req.getOps() == null) {
            log.warn("RoomCtlReq has empty ops: {}", req);
            return false;
        }

        return true;
    }

    /**
     * 进入离开live-room
     */
    private void handleLiveRoomCtl(RoomCtlReq roomCtlReq) {
        try {
            switch (roomCtlReq.getOps()) {
                case RoomCtlType.ENTER_ROOM_OPS:
                    enterLiveRoom(roomCtlReq);
                    break;
                case RoomCtlType.EXIT_ROOM_OPS:
                    exitLiveRoom(roomCtlReq.getPlatformKey());
                    break;
                default:
                    log.warn("unsupported operation: {} for handleLiveRoomCtl", roomCtlReq);
            }
        } catch (Exception e) {
            log.error("Error handling live room control: {}", roomCtlReq, e);
        }
    }

    /**
     * 进入离开video-room
     */
    private void handleVideoRoomCtl(RoomCtlReq roomCtlReq) {
        try {
            switch (roomCtlReq.getOps()) {
                case RoomCtlType.ENTER_ROOM_OPS:
                    enterVideoRoom(roomCtlReq);
                    break;
                case RoomCtlType.EXIT_ROOM_OPS:
                    exitVideoRoom(roomCtlReq.getPlatformKey());
                    break;
                default:
                    log.warn("unsupported operation: {} for handleVideoRoomCtl", roomCtlReq);
            }
        } catch (Exception e) {
            log.error("Error handling video room control: {}", roomCtlReq, e);
        }
    }

    /**
     * 进入直播房间
     */
    private void enterLiveRoom(RoomCtlReq roomCtlReq) {
        String memberId = roomCtlReq.getMemberId();
        String platformKey = roomCtlReq.getPlatformKey();
        String roomId = roomCtlReq.getRoom();

        if (!StringUtils.hasText(memberId) || !StringUtils.hasText(roomId)) {
            log.warn("Invalid parameters for enterLiveRoom: memberId={}, roomId={}", memberId, roomId);
            return;
        }

        try {
            Channel nettyChannel = getMemberNettyChannel(platformKey);
            if (nettyChannel == null) {
                log.warn("LiveRoom enter failed, member channel not found platformKey={} roomId={}", platformKey, roomId);
                return;
            }

            LiveRoomBucket liveRoomBucket = cometService.hashLiveBucket(platformKey);
            liveRoomBucket.putChannel(roomId, new MessageChannel(memberId, platformKey, nettyChannel));
            channelCacheService.whenEnterLiveRoom(memberId, platformKey, roomId);

            log.info("Member {} entered live room {} successfully", memberId, roomId);
        } catch (Exception e) {
            log.error("Error entering live room for member {} room {}", memberId, roomId, e);
        }
    }

    /**
     * 进入视频房间
     */
    private void enterVideoRoom(RoomCtlReq roomCtlReq) {
        String platformKey = roomCtlReq.getPlatformKey();
        String roomId = roomCtlReq.getRoom();
        String memberId = roomCtlReq.getMemberId();

        if (!StringUtils.hasText(memberId) || !StringUtils.hasText(roomId)) {
            log.warn("Invalid parameters for enterVideoRoom: memberId={}, roomId={}", memberId, roomId);
            return;
        }

        try {
            Channel nettyChannel = getMemberNettyChannel(platformKey);
            if (nettyChannel == null) {
                log.warn("VideoRoom enter failed, member channel not found platformKey={} roomId={}", platformKey, roomId);
                return;
            }

            VideoRoomBucket videoRoomBucket = cometService.hashVideoBucket(platformKey);
            videoRoomBucket.putChannel(roomId, new RoomMessageChannel(memberId, platformKey, nettyChannel));
            channelCacheService.whenEnterVideoRoom(memberId, platformKey, roomId);

            log.info("Member {} entered video room {} successfully", memberId, roomId);
        } catch (Exception e) {
            log.error("Error entering video room for member {} room {}", memberId, roomId, e);
        }
    }

    /**
     * ws ping心跳携带watchAt，更新视频房间的观看时点
     */
    @Override
    public void updateWatchAt(Channel channel, PingWebSocketFrame frame) {
        if (channel == null || frame == null) {
            log.debug("updateWatchAt called with null channel or frame");
            return;
        }
        // 异步执行
        dispatch(() -> updateWatchAtInternal(channel, frame));
    }

    private void updateWatchAtInternal(Channel channel, PingWebSocketFrame frame) {
        Integer watchAt = extractWatchAt(frame);
        if (watchAt == null) {
            return;
        }

        String memberId = getMemberId(channel);
        String platformKey = getPlatformKey(channel);
        if (!StringUtils.hasText(platformKey)) {
            log.debug("Empty platformKey, skipping watchAt update");
            return;
        }

        try {
            MessageChannel ch = cometService.hashVideoBucket(platformKey).channel(platformKey);
            if (ch instanceof RoomMessageChannel videoChannel) {
                videoChannel.updateWatchTime(watchAt);
                log.debug("Updated in-memory watchAt for platform {} to {}s", platformKey, watchAt);
            }
            if (StringUtils.hasText(memberId)) {
                channelCacheService.setWatchAt(memberId, platformKey, watchAt);
            }
        } catch (Exception e) {
            log.error("Error updating watchAt", e);
        }
    }

    // 解析并验证 watchAt
    private Integer extractWatchAt(PingWebSocketFrame frame) {
        try {
            ByteBuf payload = frame.content();
            if (payload == null || payload.readableBytes() < 4) {
                log.debug("Ping frame insufficient bytes for watchAt");
                return null;
            }
            int watchAt = payload.readInt();
            if (watchAt < 0) {
                log.warn("Invalid watchAt value: {}", watchAt);
                return null;
            }
            return watchAt;
        } catch (Exception e) {
            log.warn("Parse watchAt failed", e);
            return null;
        }
    }

    /**
     * 返回当前连接所在room的在线人数,作为ws ping响应的载荷
     */
    @Override
    public int roomOnlineCount(Channel channel) {
        if (channel == null) {
            log.debug("roomOnlineCount called with null channel");
            return 0;
        }

        String memberId = getMemberId(channel);
        String platformKey = getPlatformKey(channel);

        if (!validateChannelAttributes(memberId, platformKey, "roomOnlineCount")) {
            return 0;
        }

        try {
            RoomType type = channelCacheService.getRoomType(memberId, platformKey);
            if (type == null) {
                log.debug("No room type found for member {} platform {}", memberId, platformKey);
                return 0;
            }

            return switch (type) {
                case VIDEO_ROOM_TYPE -> videoRoomOnlineCount(platformKey);
                case LIVE_ROOM_TYPE -> liveRoomOnlineCount(platformKey);
            };
        } catch (Exception e) {
            log.error("Error getting room online count for member {} platform {}", memberId, platformKey, e);
            return 0;
        }
    }

    /**
     * video-room在线人数
     */
    private int videoRoomOnlineCount(String platformKey) {
        try {
            VideoRoomBucket videoRoomBucket = cometService.hashVideoBucket(platformKey);
            return videoRoomBucket.roomGlobalOnlineCountByChannel(platformKey);
        } catch (Exception e) {
            log.error("Error getting video room online count for platformKey: {}", platformKey, e);
            return 0;
        }
    }

    /**
     * live-room在线人数
     */
    private int liveRoomOnlineCount(String platformKey) {
        try {
            LiveRoomBucket liveRoomBucket = cometService.hashLiveBucket(platformKey);
            return liveRoomBucket.roomGlobalOnlineCountByChannel(platformKey);
        } catch (Exception e) {
            log.error("Error getting live room online count for platformKey: {}", platformKey, e);
            return 0;
        }
    }

    /**
     * 回复ping 信号
     * 更新ping中携带的watchAt，返回room在线人数
     */
    @Override
    public int onPing(Channel incoming, PingWebSocketFrame frame) {
        if (incoming == null) {
            log.debug("onPing called with null channel");
            return 0;
        }

        try {
            // 更新观看时间
            updateWatchAt(incoming, frame);

            // 更新心跳时间
            String memberId = getMemberId(incoming);
            String platformKey = getPlatformKey(incoming);
            if (validateChannelAttributes(memberId, platformKey, "onPing")) {
                channelCacheService.addHeartbeatTime(memberId, platformKey, Instant.now().getEpochSecond());
            }

            // 返回房间在线人数
            return roomOnlineCount(incoming);

        } catch (Exception e) {
            log.error("Error processing ping", e);
            return 0;
        }
    }

    @Override
    public void destroy() throws Exception {
        if (shutdownInitiated.compareAndSet(false, true)) {
            log.info("Starting graceful shutdown of ChannelManageService...");

            executor.shutdown();
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                log.warn("Executor shutdown timeout, forcing shutdown");
                executor.shutdownNow();

                if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                    log.error("Executor failed to terminate gracefully");
                }
            }

            log.info("ChannelManageService shutdown completed");
        }
    }
}
