package tiktoc.comet.bucket;

import lombok.extern.slf4j.Slf4j;
import tiktoc.comet.config.BucketConfig;
import tiktoc.comet.room.VideoRoom;
import tiktoc.common.dto.message.BatchBroadcastVideoRoomReq;
import tiktoc.common.dto.message.BroadcastVideoRoomPayload;

/**
 * 视频连接bucket
 *
 * @author huangqiang 2025/4/28 下午9:34
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class VideoRoomBucket extends RoomBucket<BroadcastVideoRoomPayload, VideoRoom, BatchBroadcastVideoRoomReq> {

    public VideoRoomBucket(BucketConfig bucketConfig) {
        super(bucketConfig, "video-room-chan", BatchBroadcastVideoRoomReq::getRoomId, BatchBroadcastVideoRoomReq::getPayloadList);
    }

    @Override
    protected VideoRoom createRoom(String roomId) {
        return new VideoRoom(roomId);
    }
}
