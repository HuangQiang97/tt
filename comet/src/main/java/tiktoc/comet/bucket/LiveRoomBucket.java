package tiktoc.comet.bucket;

import lombok.extern.slf4j.Slf4j;
import tiktoc.comet.config.BucketConfig;
import tiktoc.comet.room.LiveRoom;
import tiktoc.common.dto.message.BatchBroadcastLiveRoomReq;
import tiktoc.common.dto.message.BroadcastLiveRoomPayload;

/**
 * 直播连接bucket
 *
 * @author huangqiang 2025/4/28 下午9:34
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class LiveRoomBucket extends RoomBucket<BroadcastLiveRoomPayload, LiveRoom, BatchBroadcastLiveRoomReq> {

    public LiveRoomBucket(BucketConfig bucketConfig) {
        super(bucketConfig, "live-room-chan", BatchBroadcastLiveRoomReq::getRoomId, BatchBroadcastLiveRoomReq::getPayloadList);
    }

    @Override
    protected LiveRoom createRoom(String roomId) {
        return new LiveRoom(roomId);
    }
}
