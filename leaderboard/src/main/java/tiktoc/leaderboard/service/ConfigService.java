package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.service.impl.ConfigServiceImpl;
import tiktoc.mbg.model.LmsLeaderboardRule;

import java.util.Arrays;
import java.util.List;

public interface ConfigService {
    String SEPARATOR = ":";
    int LOCK_TIMEOUT_SECONDS = 3;
    // 分数区间配置
    List<ConfigServiceImpl.ScoreRange> SCORE_RANGES = Arrays.asList(
            new ConfigServiceImpl.ScoreRange(0, 100, "[0-100)"),
            new ConfigServiceImpl.ScoreRange(100, 200, "[100-200)"),
            new ConfigServiceImpl.ScoreRange(200, 300, "[200-300)"),
            new ConfigServiceImpl.ScoreRange(300, 400, "[300-400)"),
            new ConfigServiceImpl.ScoreRange(400, Long.MAX_VALUE, "[400-MAX)")
    );

    /**
     * 加载榜单配置
     */
    List<LeaderboardConfig> loadConfig();

    /**
     * 加载分数配置
     */
    List<LmsLeaderboardRule> loadScoreRule();

    /**
     * 分数区间配置
     */
    record ScoreRange(long minScore, long maxScore, String suffix) {
    }
}
