package tiktoc.leaderboard.service;

import tiktoc.mbg.model.LmsLeaderboardData;

import java.util.List;

/**
 * 榜单缓存服务接口
 */
public interface UpdateEntityService {

    /**
     * 更新榜单数据
     */
    void updateRank(String rankId, String sunKey, List<LmsLeaderboardData> updates);

    void initLeaderboard(String rankId, String subKey, String leaderBoardKey);
}
