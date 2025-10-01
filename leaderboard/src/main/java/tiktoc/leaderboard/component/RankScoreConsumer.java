package tiktoc.leaderboard.component;

import lombok.extern.slf4j.Slf4j;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.service.RedisService;
import tiktoc.leaderboard.dto.RankUpdateEvent;
import tiktoc.leaderboard.service.UpdateEntityService;

import java.util.Map;
import java.util.function.Consumer;

/**
 * 每个榜单的礼物交互计数器消费者，消费缓存的交互数据，批量更新到Redis
 */
@Slf4j
public class RankScoreConsumer implements Consumer<Map<Long, Integer>> {

    private final RedisService redisService;
    private final UpdateEntityService updateEntityService;

    private final String rankId;
    private final String subRankKey;
    private final String leaderBoardKey;


    public RankScoreConsumer(RankUpdateEvent event,
                             RedisService redisService,
                             UpdateEntityService updateEntityService) {
        this.rankId = event.getRankId();
        this.subRankKey = event.getSubRankKey();
        this.leaderBoardKey = event.getLeaderboardKey();
        this.redisService = redisService;
        this.updateEntityService = updateEntityService;
    }

    /**
     * 消费计数器数据，批量更新到redis和数据库
     * k=entryId,v=score
     */
    @Override
    public void accept(Map<Long, Integer> counterMap) {
        if (counterMap == null || counterMap.isEmpty()) {
            log.debug("Empty counter map for leaderboard: {}", leaderBoardKey);
            return;
        }

        try {
            log.info("Processing {} score updates for leaderboard: {}", counterMap.size(), leaderBoardKey);

            // 判断是否已初始化: 使用第0分片 key
            String shard0Key = CacheKeyPrefix.LEADERBOARD_DATA_PREDIX + leaderBoardKey + ":0";
            if (!redisService.hasKey(shard0Key)) {
                log.info("Initializing leaderboard data for key: {}", leaderBoardKey);
                // 触发从数据库加载
                updateEntityService.initLeaderboard(leaderBoardKey);
            }
            // 批量更新到redis及数据库
            updateEntityService.updateRank(rankId, subRankKey, counterMap);
            log.debug("Successfully updated scores for leaderboard: {}", leaderBoardKey);
        } catch (Exception e) {
            log.error("Failed to process score updates for leaderboard: {}, counterMap: {}",
                    leaderBoardKey, counterMap, e);
            throw e;
        }
    }

}
