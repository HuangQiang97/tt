package tiktoc.leaderboard.service;

import java.util.Map;

/**
 * 榜单缓存服务接口
 */
public interface UpdateEntityService {

    /**
     * 更新榜单数据
     */
    void updateRank(String rankId, String sunKey, Map<Long, Integer> counterMap);

    public void initLeaderboard(String leaderBoardKey);
}
