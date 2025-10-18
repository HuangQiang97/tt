package tiktoc.leaderboard.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tiktoc.common.component.TimeRingCounter;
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
    private final UpdateEntityService updateEntityService;
    private final Map<String, TimeRingCounter> counterMap;
    private final DatabaseService databaseService;
    // 聚合时间环大小
    @Value("${time-ring-counter.ring-size}")
    private int ringSize;
    // 聚合时间环消费者线程数
    @Value("${time-ring-counter.consumer-threads}")
    private int consumerThreads;

    @Value("${cache-policy}")
    private String cachePolicy;

    @Autowired
    public UpdateLeaderboardServiceImpl(UpdateEntityService updateEntityService,
                                        DatabaseService databaseService) {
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
                            ringSize,
                            consumerThreads,
                            new RankScoreConsumer(
                                    event,
                                    updateEntityService,
                                    databaseService,
                                    cachePolicy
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
