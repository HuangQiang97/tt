package tiktoc.common.constant;

/**
 * MQ topic配置常量
 *
 * @author huangqiang
 * @version 1.0
 */
public class MqTopic {
    // 视频编码任务
    public static final String CHUNK_PROCESS_TASK_TOPIC = "CHUNK_PROCESS_TASK_TOPIC";
    public static final String CHUNK_UPDATE_STATUS_TOPIC = "CHUNK_UPDATE_STATUS_TOPIC";
    public static final String CHUNK_PROCESS_COMPLETE_TOPIC = "CHUNK_PROCESS_COMPLETE_TOPIC";
    public static final String VIDEO_PROCESS_COMPLETE_TOPIC = "VIDEO_PROCESS_COMPLETE_TOPIC";

    // 消息推送相关主题
    public static final String VIDEO_ROOM_PUSH_MESSAGE_TOPIC = "VIDEO_ROOM_PUSH_MESSAGE_TOPIC";
    public static final String LIVE_ROOM_PUSH_MESSAGE_TOPIC = "LIVE_ROOM_PUSH_MESSAGE_TOPIC";
    public static final String MEMBER_PUSH_MESSAGE_TOPIC = "MEMBER_PUSH_MESSAGE_TOPIC";
    public static final String BROADCAST_MESSAGE_TOPIC = "BROADCAST_MESSAGE_TOPIC";
    public static final String ROOM_CTL_TOPIC = "ROOM_CTL_TOPIC";

    // 关注相关主题
    public static final String MEMBER_FOLLOW_EVENT_TOPIC = "MEMBER_FOLLOW_EVENT_TOPIC";
    public static final String BF_FILTER_UPDATE_EVENT_TOPIC = "BF_FILTER_UPDATE_EVENT_TOPIC";

    // post相关主题
    public static final String POST_CREATION_TOPIC = "POST_CREATION_TOPIC";
    public static final String MEMBER_POST_INTERACTION_TOPIC = "MEMBER_POST_INTERACTION_TOPIC";

    // 排行榜
    public static final String SEND_GIFT_EVENT_TOPIC = "SEND_GIFT_EVENT_TOPIC";
    public static final String UPDATE_RANK_EVENT_TOPIC = "UPDATE_RANK_EVENT_TOPIC";
        public static final String BATCH_UPDATE_RANK_EVENT_TOPIC = "BATCH_UPDATE_RANK_EVENT_TOPIC";
    private MqTopic() {

    }

}