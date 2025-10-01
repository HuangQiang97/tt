package tiktoc.leaderboard.service;

import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.service.impl.ConfigServiceImpl;
import tiktoc.mbg.model.LmsLeaderboardRule;

import java.util.Arrays;
import java.util.List;

public interface ConfigService {
    public static final String SEPARATOR = ":";
    public static final int LOCK_TIMEOUT_SECONDS = 3;
    // 分数区间配置
    public static final List<ConfigServiceImpl.ScoreRange> SCORE_RANGES = Arrays.asList(
            new ConfigServiceImpl.ScoreRange(0, 1000, "0-1000"),
            new ConfigServiceImpl.ScoreRange(1001, 5000, "1001-5000"),
            new ConfigServiceImpl.ScoreRange(5001, 10000, "5001-10000"),
            new ConfigServiceImpl.ScoreRange(10001, 20000, "10001-20000"),
            new ConfigServiceImpl.ScoreRange(20001, Long.MAX_VALUE, "20001-max")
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
    public record ScoreRange(long minScore, long maxScore, String suffix) {
    }
}
