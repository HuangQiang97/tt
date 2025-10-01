package tiktoc.push.component;

import lombok.extern.slf4j.Slf4j;
import tiktoc.common.dto.message.BatchBroadcastVideoRoomReq;
import tiktoc.common.dto.message.BroadcastVideoRoomPayload;
import tiktoc.common.dto.message.BroadcastVideoRoomReq;
import tiktoc.push.config.RoomConfig;
import tiktoc.push.service.PushService;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * 视频房间
 *
 * @author huangqiang 2025/4/24 下午9:54
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class VideoRoom extends Room<BroadcastVideoRoomReq, BroadcastVideoRoomPayload, BatchBroadcastVideoRoomReq> {

    public VideoRoom(String roomId, RoomConfig roomConfig,
                     PushService pushService,
                     Function<BroadcastVideoRoomReq, BroadcastVideoRoomPayload> payloadConstructor,
                     BiFunction<String, List<BroadcastVideoRoomPayload>, BatchBroadcastVideoRoomReq> batchPayloadConstructor) {
        super(roomId, roomConfig, pushService, payloadConstructor, batchPayloadConstructor);
    }

    @Override
    void deleteRoom(PushService pushService, String roomId) {
        pushService.deleteVideoRoom(roomId);
    }

    @Override
    void broadcastRoom(PushService pushService, byte[] data) {
        pushService.broadcastVideoRoom(data);
    }

}