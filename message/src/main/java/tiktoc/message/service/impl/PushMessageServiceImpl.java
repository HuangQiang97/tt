package tiktoc.message.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.PushMessageType;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.dto.message.*;
import tiktoc.common.exception.ApiException;
import tiktoc.message.dao.*;
import tiktoc.message.service.MemberDiscoveryCacheService;
import tiktoc.message.util.LiveMessageDisplayLimiter;
import tiktoc.message.util.VideoMessageDisplayLimiter;

import java.util.*;

/**
 * 消息推送服务
 */
@Slf4j
@Service
public class PushMessageServiceImpl implements tiktoc.message.service.PushMessageService {

    private final MemberDiscoveryCacheService memberDiscoveryCacheService;
    private final VideoRoomMessageProvider videoRoomMessageProvider;
    private final LiveRoomMessageProvider liveRoomMessageProvider;
    private final BroadcastMessageProvider broadcastMessageProvider;
    private final PrivateMessageProvider privateMessageProvider;
    private final LiveMessageDisplayLimiter liveMessageDisplayLimiter;
    private final VideoMessageDisplayLimiter videoMessageDisplayLimiter;
    private final RoomCtlEventProvider ctlEventProvider;
    // 直播room消息限流配置
    // 令牌桶令牌速率
    @Value("${rate-limiter.live.rate}")
    private int liveMessageRate;
    // 令牌桶容量
    @Value("${rate-limiter.live.cap}")
    private int liveMessageCap;

    // 视频房间消息限流配置
    // 令牌桶令牌速率
    @Value("${rate-limiter.video.rate}")
    private int videoMessageRate;
    // 令牌桶容量
    @Value("${rate-limiter.video.cap}")
    private int videoMessageCap;


    @Autowired
    public PushMessageServiceImpl(
            MemberDiscoveryCacheService memberDiscoveryCacheService,
            VideoRoomMessageProvider videoRoomMessageProvider,
            LiveRoomMessageProvider liveRoomMessageProvider,
            PrivateMessageProvider privateMessageProvider,
            BroadcastMessageProvider broadcastMessageProvider,
            LiveMessageDisplayLimiter liveMessageDisplayLimiter,
            VideoMessageDisplayLimiter videoMessageDisplayLimiter,
            RoomCtlEventProvider ctlEventProvider) {
        this.memberDiscoveryCacheService = memberDiscoveryCacheService;
        this.videoRoomMessageProvider = videoRoomMessageProvider;
        this.liveRoomMessageProvider = liveRoomMessageProvider;
        this.privateMessageProvider = privateMessageProvider;
        this.broadcastMessageProvider = broadcastMessageProvider;
        this.liveMessageDisplayLimiter = liveMessageDisplayLimiter;
        this.videoMessageDisplayLimiter = videoMessageDisplayLimiter;
        this.ctlEventProvider = ctlEventProvider;

    }

    @Override
    public void pushVideoRoom(PushMessageReq message) {
        String roomId = message.getRoom();
        Integer messageAt = message.getMessageAt();
        // 以视频+分钟为单位全局限流，保证视频房间的一分钟内的弹幕展示平滑
        // 不同于本地限流用于保护实例负载正常，视频消息限流器保证一个视频内用户看到的消息平滑，需要使用全局限流
        if (videoMessageDisplayLimiter.acquire(roomId, messageAt, videoMessageRate, videoMessageCap)) {
            BroadcastVideoRoomReq req = new BroadcastVideoRoomReq(
                    message.getMemberId(),
                    roomId,
                    messageAt,
                    message.getMsg(),
                    UUID.randomUUID().toString(),
                    new Date()
            );
            videoRoomMessageProvider.send(req);
        } else {
            // 私信通道发送给发送用户，保证用户体验
            Long memberId = message.getMemberId();
            List<String> recipients = Collections.singletonList(String.valueOf(memberId));
            Map<String, List<String>> cometSubkeyMap = routeCometByMemberIds(recipients);
            // 向每个comet-server发送消息
            for (Map.Entry<String, List<String>> entry : cometSubkeyMap.entrySet()) {
                PushMembersReq req = new PushMembersReq(entry.getKey(), entry.getValue(), message.getMsg());
                req.setType(PushMessageType.FAKE_MSG_VIDEO_ROOM);
                req.setRoom(roomId);
                req.setMessageAt(messageAt);
                privateMessageProvider.send(req);
            }
            log.info("video room message rate limited, roomId: {}, messageAt: {}, memberId: {}", roomId, messageAt, memberId);
        }
    }

    @Override
    public void pushLiveRoom(PushMessageReq message) {
        String roomId = message.getRoom();
        // 以视频为单位全局限流，保证直播房间的弹幕展示平滑
        // 不同于本地限流用于保护实例负载正常，直播消息限流器保证一个直播房间内用户看到的消息平滑，需要使用全局限流
        if (liveMessageDisplayLimiter.acquire(roomId, liveMessageRate, liveMessageCap)) {
            BroadcastLiveRoomReq req = new BroadcastLiveRoomReq(
                    message.getRoom(),
                    message.getMsg()
            );
            liveRoomMessageProvider.send(req);
        } else {
            // 私信通道发送给发送用户，保证用户体验
            Long memberId = message.getMemberId();
            List<String> recipients = Collections.singletonList(String.valueOf(memberId));
            Map<String, List<String>> cometSubkeyMap = routeCometByMemberIds(recipients);
            // 向每个comet-server发送消息
            for (Map.Entry<String, List<String>> entry : cometSubkeyMap.entrySet()) {
                PushMembersReq req = new PushMembersReq(entry.getKey(), entry.getValue(), message.getMsg());
                req.setType(PushMessageType.FAKE_MSG_LIVE_ROOM);
                req.setRoom(roomId);
                privateMessageProvider.send(req);
            }
            log.info("live room message rate limited, roomId: {}, memberId: {}", roomId, memberId);
        }
    }

    @Override
    public void pushMembers(PushMessageReq message) {
        Map<String, List<String>> cometSubkeyMap = routeCometByMemberIds(message.getRecipients());
        // 向每个comet-server发送消息
        for (Map.Entry<String, List<String>> entry : cometSubkeyMap.entrySet()) {
            PushMembersReq req = new PushMembersReq(entry.getKey(), entry.getValue(), message.getMsg());
            privateMessageProvider.send(req);
        }
    }

    /**
     * 根据用户ID列表路由到对应的comet-server
     */
    private Map<String, List<String>> routeCometByMemberIds(List<String> memberIds) {
        // 获得subKey绑定用户所在comet server
        Map<String, String> subkeyCometMap = memberDiscoveryCacheService.getKeysByMemberIds(memberIds);
        if (subkeyCometMap.isEmpty()) {
            log.warn("member subKey not found in redis, memberIds: {}", memberIds);
            throw new ApiException(ResultCode.NO_SUCH_SUBKEY);
        }
        // comet->[subKey]
        Map<String, List<String>> cometSubkeyMap = new HashMap<>();
        subkeyCometMap.forEach((subKey, comet) -> cometSubkeyMap.computeIfAbsent(comet, k -> new ArrayList<>()).add(subKey));
        return cometSubkeyMap;
    }


    @Override
    public void broadcast(PushMessageReq message) {
        BroadcastReq req = new BroadcastReq(message.getMsg(), UUID.randomUUID().toString());
        broadcastMessageProvider.send(req);
    }

    @Override
    public void roomCtl(RoomCtlReq roomCtlReq, MemberDto memberDto) {
        String platformKey = memberDto.getPlatformKey();
        Long memberId = memberDto.getMemberId();
        String cometId = memberDiscoveryCacheService.getKeysByMemberIds(Collections.singletonList(String.valueOf(memberId))).get(platformKey);
        if (cometId == null) {
            log.warn("member cometId not found in redis, memberId: {}, platformKey: {}", memberId, platformKey);
            throw new ApiException(ResultCode.NO_SUCH_SUBKEY);
        }
        // 填充控制信令
        roomCtlReq.setServerId(cometId);
        roomCtlReq.setMemberId(String.valueOf(memberId));
        roomCtlReq.setPlatformKey(platformKey);
        roomCtlReq.setIdempotentKey(UUID.randomUUID().toString());

        ctlEventProvider.send(roomCtlReq);
    }

}