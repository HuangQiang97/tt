package tiktoc.leaderboard.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.component.TimeRingCounter;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.component.RankScoreConsumer;
import tiktoc.leaderboard.dto.RankUpdateEvent;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.leaderboard.service.UpdateEntityService;
import tiktoc.leaderboard.service.UpdateLeaderboardService;

import javax.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class UpdateLeaderboardServiceImpl implements UpdateLeaderboardService {
    private final RedisService redisService;
    private final UpdateEntityService updateEntityService;
    private final Map<String, TimeRingCounter> counterMap;
    private final DatabaseService databaseService;
    // 聚合时间环大小
    @Value("${time-ring-counter.ring-size}")
    private int RING_SIZE;
    // 聚合时间环消费者线程数
    @Value("${time-ring-counter.consumer-threads}")
    private int CONSUMER_THREADS;

    @Value("${cache-policy}")
    private String CACHE_POLICY;

    @Autowired
    public UpdateLeaderboardServiceImpl(RedisService redisService, UpdateEntityService updateEntityService,
                                        DatabaseService databaseService) {
        this.redisService = redisService;
        this.updateEntityService = updateEntityService;
        this.counterMap = new ConcurrentHashMap<>();
        this.databaseService = databaseService;
    }

    @Override
    public void update(RankUpdateEvent event) {
        if (event == null || event.getLeaderboardKey() == null) {
            log.warn("Invalid rank update event: {}", event);
            return;
        }

        String leaderboardKey = event.getLeaderboardKey();
        try {
            TimeRingCounter counter = counterMap.computeIfAbsent(
                    leaderboardKey,
                    k -> new TimeRingCounter("Leaderboard-Counter-" + leaderboardKey,
                            RING_SIZE,
                            CONSUMER_THREADS,
                            new RankScoreConsumer(
                                    event,
                                    updateEntityService,
                                    databaseService,
                                    CACHE_POLICY
                            )));
            counter.increment(event.getEntry(), event.getScore());
        } catch (Exception e) {
            log.error("Failed to update rank for leaderboard: {}, event: {}", leaderboardKey, event, e);
            throw e;
        }
    }

    /**
     * 关闭所有计数器资源
     */
    @PreDestroy
    public void destroy() {
        counterMap.values().forEach(counter -> {
            try {
                counter.close();
            } catch (Exception e) {
                log.error("Failed to shutdown counter", e);
            }
        });
        counterMap.clear();
    }
}
