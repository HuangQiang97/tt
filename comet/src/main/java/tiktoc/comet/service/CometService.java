package tiktoc.comet.service;

import tiktoc.comet.bucket.LiveRoomBucket;
import tiktoc.comet.bucket.MemberBucket;
import tiktoc.comet.bucket.VideoRoomBucket;

/**
 * 用于room在线人数定时上报和用户加入离开
 *
 * @author huangqiang 2025/4/29 下午8:07
 * @version 1.0
 * @since 1.0
 */
public interface CometService {

    /**
     * 获取video-room的所有bucket
     */
    VideoRoomBucket[] getVideoRoomBuckets();

    /**
     * 获取live-room的所有bucket
     */
    LiveRoomBucket[] getLiveRoomBuckets();

    /**
     * 获取member的所有bucket
     */
    MemberBucket[] getMemberBuckets();


    /**
     * 根据platformKey获取直播房间bucket
     */
    VideoRoomBucket hashVideoBucket(String platformKey);

    /**
     * 根据platformKey获取直播房间bucket
     */
    LiveRoomBucket hashLiveBucket(String key);

    /**
     * 根据platformKey获取用户bucket
     */
    MemberBucket hashMemberBucket(String key);

}
