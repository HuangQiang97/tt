package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.RankUpdateEvent;

/**
 * 更新榜单排名的服务接口
 */
public interface UpdateLeaderboardService {
    /**
     * 更新榜单排名
     */
    void update(RankUpdateEvent event);
}
