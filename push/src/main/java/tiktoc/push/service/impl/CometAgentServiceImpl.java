package tiktoc.push.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.dto.message.BroadcastReq;
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.common.dto.message.RoomCtlReq;
import tiktoc.push.service.*;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Comet代理服务
 *
 * @author huangqiang 2025/4/23 下午10:10
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Component
public class CometAgentServiceImpl implements DisposableBean, CometAgentService {

    private final VideoRoomMessageService videoRoomMessageService;
    private final LiveRoomMessageService liveRoomMessageService;
    private final MemberMessageService memberMessageService;
    private final RoomControlMessageService roomControlMessageService;
    private final BroadcastMessageService broadcastMessageService;

    private final AtomicBoolean shutdown = new AtomicBoolean(false);

    @Autowired
    public CometAgentServiceImpl(VideoRoomMessageService videoRoomMessageService,
                                 LiveRoomMessageService liveRoomMessageService,
                                 MemberMessageService memberMessageService,
                                 RoomControlMessageService roomControlMessageService,
                                 BroadcastMessageService broadcastMessageService) {
        this.videoRoomMessageService = videoRoomMessageService;
        this.liveRoomMessageService = liveRoomMessageService;
        this.memberMessageService = memberMessageService;
        this.roomControlMessageService = roomControlMessageService;
        this.broadcastMessageService = broadcastMessageService;
    }

    @Override
    public void pushVideoRoom(byte[] payload) {
        if (shutdown.get()) {
            log.warn("CometAgentService is shutting down, rejecting video room message");
            return;
        }
        try {
            videoRoomMessageService.pushVideoRoom(payload);
        } catch (Exception e) {
            log.error("Error pushing video room message", e);
        }
    }

    @Override
    public void pushLiveRoom(byte[] payload) {
        if (shutdown.get()) {
            log.warn("CometAgentService is shutting down, rejecting live room message");
            return;
        }
        try {
            liveRoomMessageService.pushLiveRoom(payload);
        } catch (Exception e) {
            log.error("Error pushing live room message", e);
        }
    }

    @Override
    public void pushMembers(PushMembersReq payload) {
        if (shutdown.get()) {
            log.warn("CometAgentService is shutting down, rejecting member message");
            return;
        }
        try {
            memberMessageService.pushMembers(payload);
        } catch (Exception e) {
            log.error("Error pushing member message", e);
        }
    }

    @Override
    public void broadcast(BroadcastReq payload) {
        if (shutdown.get()) {
            log.warn("CometAgentService is shutting down, rejecting broadcast message");
            return;
        }
        try {
            broadcastMessageService.broadcast(payload);
        } catch (Exception e) {
            log.error("Error broadcasting message", e);
        }
    }

    @Override
    public void pushRoomCtl(RoomCtlReq payload) {
        if (shutdown.get()) {
            log.warn("CometAgentService is shutting down, rejecting room control message");
            return;
        }
        try {
            roomControlMessageService.roomCtl(payload);
        } catch (Exception e) {
            log.error("Error pushing room control message", e);
        }
    }

    @Override
    public void destroy() {
        if (shutdown.compareAndSet(false, true)) {
            log.info("Stopping CometAgentService and all message handlers...");

            try {
                videoRoomMessageService.destroy();
            } catch (Exception e) {
                log.error("Error stopping video room handler: {}", e.getMessage(), e);
            }

            try {
                liveRoomMessageService.destroy();
            } catch (Exception e) {
                log.error("Error stopping live room handler: {}", e.getMessage(), e);
            }

            try {
                memberMessageService.destroy();
            } catch (Exception e) {
                log.error("Error stopping member handler: {}", e.getMessage(), e);
            }

            try {
                roomControlMessageService.destroy();
            } catch (Exception e) {
                log.error("Error stopping room control handler: {}", e.getMessage(), e);
            }

            try {
                broadcastMessageService.destroy();
            } catch (Exception e) {
                log.error("Error stopping broadcast handler: {}", e.getMessage(), e);
            }

            log.info("CometAgentService shutdown completed.");
        }
    }
}
