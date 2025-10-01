package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.SendGiftEvent;

/**
 * 更新榜单大类
 */
public interface SendGiftService {
    /**
     * 更新榜单大类
     */
    void updateRankToType(SendGiftEvent req);
}
