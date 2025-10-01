package tiktoc.push.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.dto.message.*;
import tiktoc.push.component.LiveRoom;
import tiktoc.push.component.VideoRoom;
import tiktoc.push.config.RoomConfig;
import tiktoc.push.service.CometAgentService;
import tiktoc.push.service.PushService;

import javax.annotation.PreDestroy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 推送服务，处理视频房间和直播房间的消息推送，
 * 数据流向：message-srv->mq->pushJob->messageHandler->pushJob->comet-srv
 *
 * @author huangqiang 2025/4/24 下午9:18
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class PushServiceImpl implements PushService {
    private final CometAgentService cometAgentService;
    private final Map<String, VideoRoom> videoRooms;
    private final Map<String, LiveRoom> liveRooms;
    private final RoomConfig roomConfig;

    @Autowired
    public PushServiceImpl(RoomConfig roomConfig, CometAgentService cometAgentService) {
        this.videoRooms = new ConcurrentHashMap<>();
        this.liveRooms = new ConcurrentHashMap<>();
        this.roomConfig = roomConfig;
        this.cometAgentService = cometAgentService;
    }

    @PreDestroy
    public void destroy() {
        log.info("Shutting down PushServiceImpl, closing all rooms...");

        // 关闭所有视频房间
        videoRooms.values().forEach(room -> {
            try {
                room.close();
            } catch (Exception e) {
                log.error("Error closing video room", e);
            }
        });
        videoRooms.clear();

        // 关闭所有直播房间
        liveRooms.values().forEach(room -> {
            try {
                room.close();
            } catch (Exception e) {
                log.error("Error closing live room", e);
            }
        });
        liveRooms.clear();

        log.info("PushServiceImpl shutdown completed.");
    }

    private VideoRoom getVideoRoom(String roomID) {
        if (roomID == null || roomID.trim().isEmpty()) {
            throw new IllegalArgumentException("Room ID cannot be null or empty");
        }
        return videoRooms.computeIfAbsent(roomID, key -> {
            log.info("Creating video room {}", key);
            return new VideoRoom(key, roomConfig, this, BroadcastVideoRoomPayload::new, BatchBroadcastVideoRoomReq::new);
        });
    }

    private LiveRoom getLiveRoom(String roomID) {
        if (roomID == null || roomID.trim().isEmpty()) {
            throw new IllegalArgumentException("Room ID cannot be null or empty");
        }
        return liveRooms.computeIfAbsent(roomID, key -> {
            log.info("Creating live room {}", key);
            return new LiveRoom(key, roomConfig, this, BroadcastLiveRoomPayload::new, BatchBroadcastLiveRoomReq::new);
        });
    }

    @Override
    public void deleteVideoRoom(String videoRoomId) {
        if (videoRoomId == null) {
            return;
        }
        VideoRoom room = videoRooms.remove(videoRoomId);
        if (room != null) {
            try {
                room.close();
                log.info("VideoRoom {} deleted.", videoRoomId);
            } catch (Exception e) {
                log.error("Error closing VideoRoom {}", videoRoomId, e);
            }
        } else {
            log.warn("Attempted to delete non-existent VideoRoom: {}", videoRoomId);
        }
    }

    @Override
    public void deleteLiveRoom(String liveRoomId) {
        if (liveRoomId == null) {
            return;
        }
        LiveRoom room = liveRooms.remove(liveRoomId);
        if (room != null) {
            try {
                room.close();
                log.info("LiveRoom {} deleted.", liveRoomId);
            } catch (Exception e) {
                log.error("Error closing LiveRoom {}", liveRoomId, e);
            }
        } else {
            log.warn("Attempted to delete non-existent LiveRoom: {}", liveRoomId);
        }
    }

    /**
     * 批量处理视频房间消息
     */
    @Override
    public void consumeVideoRoomMessage(List<BroadcastVideoRoomReq> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (BroadcastVideoRoomReq message : messages) {
            if (message == null) {
                log.warn("Skipping null video room  message in batch.");
                continue;
            }
            pushVideoRoom(message);
        }
    }

    /**
     * 批量处理直播房间消息
     */
    @Override
    public void consumeLiveRoomMessage(List<BroadcastLiveRoomReq> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (BroadcastLiveRoomReq message : messages) {
            if (message == null) {
                log.warn("Skipping null live room  message in batch.");
                continue;
            }
            pushLiveRoom(message);
        }
    }

    /**
     * 处理全体广播消息
     */
    @Override
    public void consumeBroadcastMessage(BroadcastReq message) {
        if (message == null) {
            log.warn("Skipping null broadcast message.");
            return;
        }
        broadcast(message);
    }

    /**
     * 批量处理房间控制消息
     */
    @Override
    public void consumeRoomCtl(List<RoomCtlReq> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (RoomCtlReq message : messages) {
            if (message == null) {
                log.warn("Skipping null room control message in batch.");
                continue;
            }
            pushRoomCtlToRoom(message);
        }
    }

    /**
     * 批量处理成员私信消息
     */
    @Override
    public void consumeMemberMessage(List<PushMembersReq> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (PushMembersReq message : messages) {
            if (message == null) {
                log.warn("Skipping null member message in batch.");
                continue;
            }
            pushMember(message);
        }
    }

    /**
     * 推送到远程comet
     */
    private void pushMember(PushMembersReq message) {
        if (message.getServerId() == null || message.getSubKeys().isEmpty()) {
            log.warn("pushKeys requires non-empty keys and a server ID.");
            return;
        }
        cometAgentService.pushMembers(message);
    }

    /**
     * 推送到目标房间
     */
    private void pushVideoRoom(BroadcastVideoRoomReq message) {
        if (message.getRoom() == null) {
            log.warn("push video room requires a video room ID.");
            return;
        }
        try {
            VideoRoom room = getVideoRoom(message.getRoom());
            if (!room.pushMessage(message)) {
                log.warn("Failed to push message to video room {}, queue might be full", message.getRoom());
            }
        } catch (Exception e) {
            log.error("Error pushing message to video room {}", message.getRoom(), e);
        }
    }

    private void broadcast(BroadcastReq message) {
        cometAgentService.broadcast(message);
    }

    /**
     * 推送到远程comet
     */
    private void pushLiveRoom(BroadcastLiveRoomReq message) {
        if (message.getRoom() == null) {
            log.warn("push live room requires a live room ID.");
            return;
        }
        try {
            LiveRoom room = getLiveRoom(message.getRoom());
            if (!room.pushMessage(message)) {
                log.warn("Failed to push message to live room {}, queue might be full", message.getRoom());
            }
        } catch (Exception e) {
            log.error("Error pushing message to live room {}", message.getRoom(), e);
        }
    }

    @Override
    public void broadcastVideoRoom(byte[] data) {
        try {
            cometAgentService.pushVideoRoom(data);
        } catch (Exception e) {
            log.error("Error broadcasting video room data", e);
        }
    }

    @Override
    public void pushRoomCtlToRoom(RoomCtlReq message) {
        try {
            cometAgentService.pushRoomCtl(message);
        } catch (Exception e) {
            log.error("Error pushing room control message", e);
        }
    }

    @Override
    public void broadcastLiveRoom(byte[] data) {
        try {
            cometAgentService.pushLiveRoom(data);
        } catch (Exception e) {
            log.error("Error broadcasting live room data", e);
        }
    }
}