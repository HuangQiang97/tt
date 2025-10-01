package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.mbg.model.LmsLeaderboardData;
import tiktoc.mbg.model.LmsLeaderboardRule;
import tiktoc.mbg.model.UmsMember;

import java.util.List;

/**
 * 榜单数据库服务接口
 */
public interface DatabaseService {
    /**
     * 从数据库加载配置
     */
    List<LeaderboardConfig> loadConfig();

    /**
     * 从数据库加载配置
     */
    List<LmsLeaderboardRule> loadScoreRule();

    /**
     * 从数据库加载榜单成员数据
     */
    List<LmsLeaderboardData> loadLeaderBoardData(String rankId, String sunKey);

    /**
     * 更新榜单成员数据
     */
    void updateLeaderBoardData(List<LmsLeaderboardData> leaderboardDataList);

    /**
     * 从数据库加载用户基本信息用于展示
     */
    UmsMember loadEntity(Long memberId);
}
