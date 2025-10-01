package tiktoc.message.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import tiktoc.common.api.OnlineCountService;
import tiktoc.common.dto.message.CometOnlineDto;
import tiktoc.message.dao.OnlineCountDao;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 在线人数统计服务实现类
 *
 * @author huangqiang 2025/5/4 下午9:57
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@DubboService
public class OnlineCountServiceImpl implements OnlineCountService {

    private final OnlineCountDao onlineCountDao;
    // 在线状态的最大有效时间
    private final Duration MAX_OFFLINE_TIME = Duration.ofSeconds(180);
    // k=roomId,v=onlineCount
    private Map<String, Integer> globalRoomCount;

    @Autowired
    public OnlineCountServiceImpl(OnlineCountDao onlineCountDao) {
        this.onlineCountDao = onlineCountDao;
        this.globalRoomCount = new ConcurrentHashMap<>();
    }


    /**
     * 上报当前comet-server人数
     */
    @Override
    public Map<String, Integer> reportOnline(String server, Map<String, Integer> localCount) {
        Objects.requireNonNull(server, "Server identifier cannot be null");
        Objects.requireNonNull(localCount, "Room count map cannot be null");

        CometOnlineDto cometOnlineDto = new CometOnlineDto(server, localCount, Instant.now().getEpochSecond());

        onlineCountDao.updateCometOnline(cometOnlineDto);
        log.info("Successfully renewed online status for server: {}", server);
        return globalRoomCount;
    }

    /**
     * 定时任务，周期性地加载并聚合所有服务器的在线信息
     */
    @Scheduled(fixedDelayString = "${online.tick.ms:10000}")
    private void scheduleLoadOnlineTask() {
        log.info("Starting scheduled task to load online server data...");
        try {
            doAggregateOnline();
            log.info("Finished scheduled task to load online server data.");
        } catch (Exception e) {
            log.error("Error during scheduled online data loading: {}", e.getMessage(), e);
        }
    }

    /**
     * 加载所有已知服务器的在线信息，聚合room人数
     */
    private void doAggregateOnline() {

        Map<String, Integer> currentGlobalRoomCount = new HashMap<>();
        Instant now = Instant.now();

        // 遍历所有已知的服务器节点
        for (String server : onlineCountDao.allServerKeys()) {
            mergeCometOnline(server, now, currentGlobalRoomCount);
        }

        // 原子地更新全局房间计数映射
        this.globalRoomCount = new ConcurrentHashMap<>(currentGlobalRoomCount);
        log.info("Updated global room count: {} rooms found.", this.globalRoomCount.size());
    }

    /**
     * 更新当前服务器的在线人数信息，并合并到全局房间计数中
     */
    private void mergeCometOnline(String server, Instant now, Map<String, Integer> currentGlobalRoomCount) {
        CometOnlineDto cometOnlineDto = onlineCountDao.getServerOnline(server);
        // 检查获取到的数据是否有效以及时间戳
        if (cometOnlineDto == null || cometOnlineDto.getUpdated() == 0) {
            log.warn("No valid online data found for server {}", server);
            return;
        }
        // 检查在线信息是否已过期
        Instant updatedInstant = Instant.ofEpochSecond(cometOnlineDto.getUpdated());
        Duration timeSinceUpdate = Duration.between(updatedInstant, now);
        if (timeSinceUpdate.compareTo(MAX_OFFLINE_TIME) > 0) {
            log.warn("Online data for server {} is stale (updated {}s ago, deadline {}s). Deleting.",
                    server, timeSinceUpdate.getSeconds(), MAX_OFFLINE_TIME);
            if (!onlineCountDao.deleteServerOnline(server)) {
                log.warn("Failed to delete online data for server {}", server);
            }
            return;
        }
        // 并入全局计数器
        if (cometOnlineDto.getRoomCount() != null) {
            cometOnlineDto.getRoomCount().forEach((roomId, count) -> currentGlobalRoomCount.merge(roomId, count, Integer::sum));
        }
    }
}