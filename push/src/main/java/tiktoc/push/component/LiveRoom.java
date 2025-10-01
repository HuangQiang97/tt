package tiktoc.push.component;


import lombok.extern.slf4j.Slf4j;
import tiktoc.common.dto.message.BatchBroadcastLiveRoomReq;
import tiktoc.common.dto.message.BroadcastLiveRoomPayload;
import tiktoc.common.dto.message.BroadcastLiveRoomReq;
import tiktoc.push.config.RoomConfig;
import tiktoc.push.service.PushService;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * 直播房间
 *
 * @author huangqiang 2025/4/24 下午9:54
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class LiveRoom extends Room<BroadcastLiveRoomReq, BroadcastLiveRoomPayload, BatchBroadcastLiveRoomReq> {
    public LiveRoom(String roomId, RoomConfig roomConfig,
                    PushService pushService,
                    Function<BroadcastLiveRoomReq, BroadcastLiveRoomPayload> payloadConstructor,
                    BiFunction<String, List<BroadcastLiveRoomPayload>,
                            BatchBroadcastLiveRoomReq> batchPayloadConstructor) {
        super(roomId, roomConfig, pushService, payloadConstructor, batchPayloadConstructor);
    }

    @Override
    void deleteRoom(PushService pushService, String roomId) {
        pushService.deleteLiveRoom(roomId);
    }

    @Override
    void broadcastRoom(PushService pushService, byte[] data) {
        pushService.broadcastLiveRoom(data);
    }
}