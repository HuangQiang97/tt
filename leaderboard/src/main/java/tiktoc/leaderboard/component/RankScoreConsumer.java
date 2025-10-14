package tiktoc.leaderboard.component;

import lombok.extern.slf4j.Slf4j;
import tiktoc.leaderboard.dto.RankUpdateEvent;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.leaderboard.service.UpdateEntityService;
import tiktoc.mbg.model.LmsLeaderboardData;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 每个榜单的礼物交互计数器消费者，消费缓存的交互数据，批量更新到Redis
 */
@Slf4j
public class RankScoreConsumer implements Consumer<Map<Long, Integer>> {

    private final UpdateEntityService updateEntityService;
    private final DatabaseService databaseService;
    private final String rankId;
    private final String subRankKey;
    private final String leaderBoardKey;
    private final String cachePolicy;

    public RankScoreConsumer(RankUpdateEvent event,
                             UpdateEntityService updateEntityService,
                             DatabaseService databaseService,
                             String cachePolicy) {
        this.rankId = event.getRankId();
        this.subRankKey = event.getSubRankKey();
        this.leaderBoardKey = event.getLeaderboardKey();
        this.updateEntityService = updateEntityService;
        this.databaseService = databaseService;
        this.cachePolicy = cachePolicy;
    }

    /**
     * 消费计数器数据，批量更新到redis和数据库
     * k=entryId,v=score
     */
    @Override
    public void accept(Map<Long, Integer> counterMap) {
        // 将时间编码到分数中，时间越早小数部分的值越大
        // (10年时间范围315360000000毫秒-(当前时间-20250101000000毫秒))/10年时间范围315360000000毫秒
        double deltaTime = (315360000000.0 - (Instant.now().toEpochMilli() - 1735689600000L)) / 315360000000.0;

        if (counterMap == null || counterMap.isEmpty()) {
            log.debug("Empty counter map for leaderboard: {}", leaderBoardKey);
            return;
        }

        try {
            log.info("Processing {} score updates for leaderboard: {}", counterMap.size(), leaderBoardKey);

            // 过滤掉分数增量为0的项
            Map<Long, Double> filteredCounterMap = new HashMap<>();
            for (Map.Entry<Long, Integer> entry : counterMap.entrySet()) {
                Integer v = entry.getValue();
                if (v != null && v != 0) {
                    filteredCounterMap.put(entry.getKey(), v + deltaTime);
                }
            }

            if (filteredCounterMap.isEmpty()) {
                log.debug("No non-zero score updates for leaderboard: {}", leaderBoardKey);
                return;
            }
            switch (cachePolicy) {
                case "aside":
                    // 使用原子性增量更新到数据库，避免并发问题
                    databaseService.incrementScores(rankId, subRankKey, filteredCounterMap);

                    // 批量加载更新后的实体
                    List<Long> entityIds = new ArrayList<>(filteredCounterMap.keySet());
                    List<LmsLeaderboardData> updatedData = databaseService.loadEntities(rankId, subRankKey, entityIds);

                    // 批量更新到redis
                    updateEntityService.updateRank(rankId, subRankKey, updatedData);
                    break;
                case "through":
                    updateEntityService.updateRank(rankId, subRankKey, filteredCounterMap);
                    break;
                default:
                    log.error("Invalid CACHE_POLICY: {}", cachePolicy);
            }

            log.debug("Successfully upserted {} entities (requested {}, filtered {}) for leaderboard: {}",
                    filteredCounterMap.size(), counterMap.size(), filteredCounterMap.size(), leaderBoardKey);
        } catch (Exception e) {
            log.error("Failed to process score updates for leaderboard: {}, counterMap size: {}", leaderBoardKey, counterMap.size(), e);
            throw e;
        }
    }

}
