package tiktoc.comet.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tiktoc.comet.service.ChannelCacheService;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.constant.RoomType;
import tiktoc.common.service.RedisService;

/**
 * 用户连接状态缓存
 *
 * @author huangqiang 2025/5/4 下午2:23
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class ChannelCacheServiceImpl implements ChannelCacheService {
    private final RedisService redisService;

    @Autowired
    public ChannelCacheServiceImpl(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 参数验证辅助方法
     */
    private boolean validateBasicParams(String memberId, String platformKey) {
        if (!StringUtils.hasText(memberId)) {
            log.warn("MemberId is null or empty");
            return false;
        }
        if (!StringUtils.hasText(platformKey)) {
            log.warn("PlatformKey is null or empty for memberId: {}", memberId);
            return false;
        }
        return true;
    }

    /**
     * platformKey对应roomType操作
     */
    private boolean setRoomType(String memberId, String platformKey, RoomType roomType) {
        if (!validateBasicParams(memberId, platformKey) || roomType == null) {
            log.warn("Invalid parameters for setRoomType: memberId={}, platformKey={}, roomType={}",
                    memberId, platformKey, roomType);
            return false;
        }

        try {
            String key = CacheKeyPrefix.ROOM_TYPE_PREFIX + memberId;
            redisService.hSet(key, platformKey, roomType.name());
            log.debug("Set room type for member {}: {} -> {}", memberId, platformKey, roomType);
            return true;
        } catch (Exception e) {
            log.error("Failed to set room type for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    @Override
    public RoomType getRoomType(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return null;
        }

        try {
            String key = CacheKeyPrefix.ROOM_TYPE_PREFIX + memberId;
            Object value = redisService.hGet(key, platformKey);
            if (value instanceof String type) {
                return parseRoomType(type, memberId, platformKey);
            }
            log.debug("No room type found for member {} platform {}", memberId, platformKey);
            return null;
        } catch (Exception e) {
            log.error("Failed to get room type for member {} platform {}", memberId, platformKey, e);
            return null;
        }
    }

    private RoomType parseRoomType(String type, String memberId, String platformKey) {
        try {
            RoomType roomType = RoomType.valueOf(type);
            log.debug("Retrieved room type for member {}: {} -> {}", memberId, platformKey, roomType);
            return roomType;
        } catch (IllegalArgumentException e) {
            log.warn("Invalid room type value '{}' for member {} platform {}", type, memberId, platformKey);
            return null;
        }
    }

    private boolean deleteRoomType(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return false;
        }

        try {
            String key = CacheKeyPrefix.ROOM_TYPE_PREFIX + memberId;
            Long deleted = redisService.hDel(key, platformKey);
            boolean success = deleted != null && deleted > 0;
            log.debug("Delete room type for member {}: {} -> {}", memberId, platformKey, success);
            return success;
        } catch (Exception e) {
            log.error("Failed to delete room type for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    /**
     * platformKey对应roomId操作
     */
    private boolean setRoomId(String memberId, String platformKey, String roomId) {
        if (!validateBasicParams(memberId, platformKey) || !StringUtils.hasText(roomId)) {
            log.warn("Invalid parameters for setRoomId: memberId={}, platformKey={}, roomId={}",
                    memberId, platformKey, roomId);
            return false;
        }

        try {
            String key = CacheKeyPrefix.ROOM_ID_PREFIX + memberId;
            redisService.hSet(key, platformKey, roomId);
            log.debug("Set room ID for member {}: {} -> {}", memberId, platformKey, roomId);
            return true;
        } catch (Exception e) {
            log.error("Failed to set room ID for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    private boolean deleteRoomId(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return false;
        }

        try {
            String key = CacheKeyPrefix.ROOM_ID_PREFIX + memberId;
            Long deleted = redisService.hDel(key, platformKey);
            boolean success = deleted != null && deleted > 0;
            log.debug("Delete room ID for member {}: {} -> {}", memberId, platformKey, success);
            return success;
        } catch (Exception e) {
            log.error("Failed to delete room ID for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    /**
     * platformKey对应连接观看进度操作
     */
    @Override
    public void setWatchAt(String memberId, String platformKey, int watchAt) {
        if (!validateBasicParams(memberId, platformKey)) {
            return;
        }

        if (watchAt < 0) {
            log.warn("Invalid watchAt value {} for member {} platform {}", watchAt, memberId, platformKey);
            return;
        }

        try {
            String key = CacheKeyPrefix.VIDEO_WATCH_AT_PREFIX + memberId;
            redisService.hSet(key, platformKey, watchAt);
            log.debug("Set watch time for member {}: {} -> {}s", memberId, platformKey, watchAt);
        } catch (Exception e) {
            log.error("Failed to set watch time for member {} platform {}", memberId, platformKey, e);
        }
    }

    private boolean deleteWatchAt(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return false;
        }

        try {
            String key = CacheKeyPrefix.VIDEO_WATCH_AT_PREFIX + memberId;
            Long deleted = redisService.hDel(key, platformKey);
            boolean success = deleted != null && deleted > 0;
            log.debug("Delete watch time for member {}: {} -> {}", memberId, platformKey, success);
            return success;
        } catch (Exception e) {
            log.error("Failed to delete watch time for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    /**
     * platformKey对应连接所在comet-id操作
     */
    private boolean deleteMemberCometConn(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return false;
        }

        try {
            String key = CacheKeyPrefix.MEMBER_COMET_CONN_PREFIX + memberId;
            Long deleted = redisService.hDel(key, platformKey);
            boolean success = deleted != null && deleted > 0;
            log.debug("Delete comet connection for member {}: {} -> {}", memberId, platformKey, success);
            return success;
        } catch (Exception e) {
            log.error("Failed to delete comet connection for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    private boolean setMemberCometConn(String memberId, String platformKey, String cometId) {
        if (!validateBasicParams(memberId, platformKey) || !StringUtils.hasText(cometId)) {
            log.warn("Invalid parameters for setMemberCometConn: memberId={}, platformKey={}, cometId={}",
                    memberId, platformKey, cometId);
            return false;
        }

        try {
            String key = CacheKeyPrefix.MEMBER_COMET_CONN_PREFIX + memberId;
            redisService.hSet(key, platformKey, cometId);
            log.debug("Set comet connection for member {}: {} -> {}", memberId, platformKey, cometId);
            return true;
        } catch (Exception e) {
            log.error("Failed to set comet connection for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    /**
     * 更新心跳时间戳
     */
    @Override
    public void addHeartbeatTime(String memberId, String platformKey, Long heartbeat) {
        if (!validateBasicParams(memberId, platformKey) || heartbeat == null || heartbeat <= 0) {
            log.warn("Invalid parameters for addHeartbeatTime: memberId={}, platformKey={}, heartbeat={}",
                    memberId, platformKey, heartbeat);
            return;
        }

        try {
            String key = CacheKeyPrefix.HEARTBEAT_PREFIX + memberId;
            redisService.hSet(key, platformKey, heartbeat);
            log.debug("Set heartbeat for member {}: {} -> {}", memberId, platformKey, heartbeat);
        } catch (Exception e) {
            log.error("Failed to set heartbeat for member {} platform {}", memberId, platformKey, e);
        }
    }

    /**
     * 删除心跳时间戳
     */
    private boolean deleteHeartbeatTime(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            return false;
        }

        try {
            String key = CacheKeyPrefix.HEARTBEAT_PREFIX + memberId;
            Long deleted = redisService.hDel(key, platformKey);
            boolean success = deleted != null && deleted > 0;
            log.debug("Delete heartbeat for member {}: {} -> {}", memberId, platformKey, success);
            return success;
        } catch (Exception e) {
            log.error("Failed to delete heartbeat for member {} platform {}", memberId, platformKey, e);
            return false;
        }
    }

    @Override
    public void whenEnter(String memberId, String platformKey, String cometId) {
        if (!validateBasicParams(memberId, platformKey) || !StringUtils.hasText(cometId)) {
            log.error("Invalid parameters for whenEnter: memberId={}, platformKey={}, cometId={}",
                    memberId, platformKey, cometId);
            return;
        }

        log.info("Member {} entering on platform {} via comet {}", memberId, platformKey, cometId);

        try {
            boolean connSet = setMemberCometConn(memberId, platformKey, cometId);
            addHeartbeatTime(memberId, platformKey, System.currentTimeMillis());

            if (!connSet) {
                log.warn("Failed to set comet connection during member entry");
            } else {
                log.info("Successfully processed member entry for {} on {}", memberId, platformKey);
            }
        } catch (Exception e) {
            log.error("Error during member entry for {} on {}", memberId, platformKey, e);
        }
    }

    @Override
    public void whenExit(String memberId, String platformKey) {
        if (!validateBasicParams(memberId, platformKey)) {
            log.error("Invalid parameters for whenExit: memberId={}, platformKey={}", memberId, platformKey);
            return;
        }

        log.info("Member {} exiting from platform {}", memberId, platformKey);

        try {
            // 批量删除所有相关缓存
            Boolean[] results = {
                    deleteMemberCometConn(memberId, platformKey),
                    deleteHeartbeatTime(memberId, platformKey),
                    deleteRoomType(memberId, platformKey),
                    deleteRoomId(memberId, platformKey),
                    deleteWatchAt(memberId, platformKey)
            };

            long successCount = java.util.Arrays.stream(results).mapToLong(r -> Boolean.TRUE.equals(r) ? 1 : 0).sum();
            log.info("Member exit cleanup for {} on {}: {}/5 operations successful",
                    memberId, platformKey, successCount);

        } catch (Exception e) {
            log.error("Error during member exit cleanup for {} on {}", memberId, platformKey, e);
        }
    }

    @Override
    public void whenEnterLiveRoom(String memberId, String platformKey, String liveRoomId) {
        if (!validateBasicParams(memberId, platformKey) || !StringUtils.hasText(liveRoomId)) {
            log.error("Invalid parameters for whenEnterLiveRoom: memberId={}, platformKey={}, liveRoomId={}",
                    memberId, platformKey, liveRoomId);
            return;
        }

        log.info("Member {} entering live room {} on platform {}", memberId, liveRoomId, platformKey);

        try {
            boolean typeSet = setRoomType(memberId, platformKey, RoomType.LIVE_ROOM_TYPE);
            boolean idSet = setRoomId(memberId, platformKey, liveRoomId);

            if (typeSet && idSet) {
                log.info("Successfully processed live room entry for {} into room {}", memberId, liveRoomId);
            } else {
                log.warn("Partial failure in live room entry: typeSet={}, idSet={}", typeSet, idSet);
            }
        } catch (Exception e) {
            log.error("Error during live room entry for {} into room {}", memberId, liveRoomId, e);
        }
    }

    @Override
    public void whenEnterVideoRoom(String memberId, String platformKey, String videoRoomId) {
        if (!validateBasicParams(memberId, platformKey) || !StringUtils.hasText(videoRoomId)) {
            log.error("Invalid parameters for whenEnterVideoRoom: memberId={}, platformKey={}, videoRoomId={}",
                    memberId, platformKey, videoRoomId);
            return;
        }

        log.info("Member {} entering video room {} on platform {}", memberId, videoRoomId, platformKey);

        try {
            boolean typeSet = setRoomType(memberId, platformKey, RoomType.VIDEO_ROOM_TYPE);
            boolean idSet = setRoomId(memberId, platformKey, videoRoomId);
            setWatchAt(memberId, platformKey, 0);

            if (typeSet && idSet) {
                log.info("Successfully processed video room entry for {} into room {}", memberId, videoRoomId);
            } else {
                log.warn("Partial failure in video room entry: typeSet={}, idSet={}", typeSet, idSet);
            }
        } catch (Exception e) {
            log.error("Error during video room entry for {} into room {}", memberId, videoRoomId, e);
        }
    }
}