package tiktoc.common.constant;

/**
 * Redis键前缀常量定义
 *
 * @author huangqiang 2025/5/6 上午11:23
 * @version 1.0
 * @since 1.0
 */
public class CacheKeyPrefix {
    // 登录
    public static final String AUTH_CODE_PREFIX = "UMS:AuthCode:";
    public static final String LOGIN_MEMBER_PREFIX = "UMS:LoginMember:";

    // 视频处理相关
    public static final String VIDEO_STATUS_PREFIX = "VMS:FileStatus:";
    public static final String CHUNK_LOCK_PREFIX = "VMS:SliceLock:";
    public static final String VIDEO_METADATA_PREFIX = "VMS:VideoMetadata:";
    public static final String VIDEO_PROCESS_TIME_PREFIX = "VMS:VideoProcessTime:";

    // 房间相关
    public static final String MEMBER_COMET_CONN_PREFIX = "RMS:MemberComet:";
    public static final String ROOM_TYPE_PREFIX = "RMS:RoomType:";
    public static final String ROOM_ID_PREFIX = "RMS:RoomId:";
    public static final String VIDEO_WATCH_AT_PREFIX = "RMS:WatchAt:";
    public static final String HEARTBEAT_PREFIX = "RMS:HeartbeatTime:";
    public static final String ONLINE_PREFIX = "RMS:RoomOline:";

    // 关注
    public static final String IDEMPOTENCY_KEY_PREFIX = "FMS:IdempotencyLock:";
    public static final String FOLLOWING_MEMBER_PREFIX = "FMS:Following:";
    public static final String FOLLOWED_MEMBER_PREFIX = "FMS:Followed:";
    public static final String MEMBER_FOLLOWED_COUNT_PREFIX = "FMS:FollowedCount:";
    public static final String MEMBER_FOLLOWING_COUNT_PREFIX = "FMS:FollowingCount:";
    public static final String FOLLOWED_COUNTER_REBUILD_PREFIX = "FMS:FollowedCounterRebuild:";

    // 发帖
    public static final String HOT_MEMBER_PREFIX = "PMS:HotMember:";
    public static final String POST_CONTENT_PREFIX = "PMS:Content:";
    public static final String POST_INTERACTION_COUNTER_PREFIX = "PMS:Counter:";
    public static final String POST_LIKE_PREFIX = "PMS:Likes:";
    public static final String MEMBER_POST_OUTBOX_PREFIX = "PMS:PostOutBox:";
    public static final String MEMBER_POST_INBOX_PREFIX = "PMS:PostInBox:";
    public static final String MEMBER_POST_OUTBOX_CHECKSUM_PREFIX = "PMS:OutboxChecksum:";
    public static final String MEMBER_MAX_READ_TIME = "PMS:MaxReadTime:";

    // 消息展示
    public static final String VIDEO_MESSAGE_RATE_LIMITER_PREFIX = "MMS:VideoMessageRateLimiter:";
    public static final String LIVE_MESSAGE_RATE_LIMITER_PREFIX = "MMS:LIVEMessageRateLimiter:";
    public static final String HOT_VIDEO_PREFIX = "MMS:HotVideoMessage:";

    // 排行榜
    public static final String CONSUMED_IDEMPOTENCY_KEY_PREFIX = "LMS:Consumed_Idempotency_Key_prefix:";
    public static final String LEADERBOARD_CONFIG_PREDIX = "LMS:LeaderboardConfig:";
    public static final String LEADERBOARD_RULE_PREDIX = "LMS:LeaderboardRule:";
    public static final String LEADERBOARD_DATA_PREDIX = "LMS:LeaderboardData:";
    public static final String LEADERBOARD_INIT_LOCK_PREDIX = "LMS:LeaderboardInitLock:";
    public static final String LEADERBOARD_TOTAL_CACHE_PREDIX = "LMS:LeaderboardTotal:";
    public static final String LEADERBOARD_MEMBER_LOCATION_PREDIX = "LMS:LeaderboardMemberLocation:";
    public static final String LEADERBOARD_QUANTILE_CACHE_PREDIX = "LMS:LeaderboardQuantile:";
    public static final String LEADERBOARD_LEADER_CACHE_PREDIX = "LMS:LeaderboardLeaderCache:";
    public static final String LEADERBOARD_MEMBER_META_PREDIX = "LMS:LeaderboardLeaderMemberMeta:";
    public static final String LEADERBOARD_TOP_CACHE_PREDIX = "LMS:LeaderboardLeaderTopEntity:";

    private CacheKeyPrefix() {
    }


}