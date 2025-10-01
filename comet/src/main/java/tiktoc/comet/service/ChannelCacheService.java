package tiktoc.comet.service;

import tiktoc.common.constant.RoomType;

/**
 * 用户连接状态缓存
 *
 * @author huangqiang 2025/5/4 下午2:23
 * @version 1.0
 * @since 1.0
 */
public interface ChannelCacheService {
    /**
     * platformKey对应roomType操作
     */
    RoomType getRoomType(String memberId, String platformKey);

    /**
     * platformKey对应连接观看进度操作
     */
    void setWatchAt(String memberId, String platformKey, int watchAt);

    /**
     * 更新心跳时间戳
     */
    void addHeartbeatTime(String memberId, String platformKey, Long heartbeat);

    /**
     * 建立连接
     */
    void whenEnter(String memberId, String platformKey, String cometId);

    /**
     * 退出连接
     */
    void whenExit(String memberId, String platformKey);

    /**
     * 进入live room
     */
    void whenEnterLiveRoom(String memberId, String platformKey, String liveRoomId);

    /**
     * 进入video room
     */
    void whenEnterVideoRoom(String memberId, String platformKey, String videoRoomId);
}
