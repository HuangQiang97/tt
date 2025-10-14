package tiktoc.leaderboard.service;

import tiktoc.common.dto.post.ZSetMember;
import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.mbg.model.LmsLeaderboardData;
import tiktoc.mbg.model.LmsLeaderboardRule;
import tiktoc.mbg.model.UmsMember;

import java.util.List;
import java.util.Map;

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
    List<LmsLeaderboardData> loadLeaderBoardData(String rankId, String subKey);


    /**
     * 从数据库加载用户基本信息用于展示
     */
    UmsMember loadMember(Long memberId);

    /**
     * 原子性增量更新榜单分数，避免并发问题
     */
    void incrementScores(String rankId, String subRankKey, Map<Long, Double> scoreIncrements);

    /**
     * 原子性增量更新榜单分数，避免并发问题
     */
    void batchUpdateOrInsert(String rankId, String subRankKey, List<ZSetMember> scores);

    /**
     * 批量加载指定实体（更新后一次性回写 Redis 用）
     */
    List<LmsLeaderboardData> loadEntities(String rankId, String subRankKey, List<Long> entityIds);
}
