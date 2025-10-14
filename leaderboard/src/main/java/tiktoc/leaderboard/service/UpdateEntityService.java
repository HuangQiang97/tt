package tiktoc.leaderboard.service;

import tiktoc.mbg.model.LmsLeaderboardData;

import java.util.List;
import java.util.Map;

/**
 * 榜单缓存服务接口
 */
public interface UpdateEntityService {

    /**
     * 更新榜单数据
     */
    void updateRank(String rankId, String sunKey, List<LmsLeaderboardData> updates);

    void updateRank(String rankId, String sunKey, Map<Long, Double> updates);

    void initLeaderboard(String rankId, String subKey, String leaderBoardKey);
}
