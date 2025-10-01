package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.UpdateRankTask;

/**
 * 事件在该榜单下分数
 */
public interface CalculationScoreService {
    /**
     * 计算该礼物在当前榜单下分数
     */
    int calculateScore(UpdateRankTask task);
}
