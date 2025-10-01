package tiktoc.leaderboard.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.leaderboard.dto.UpdateRankTask;
import tiktoc.leaderboard.service.CalculationScoreService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.mbg.model.LmsLeaderboardRule;

import java.util.List;

@Service
public class CalculationScoreServiceImpl implements CalculationScoreService {

    private final ConfigService configService;

    @Autowired
    public CalculationScoreServiceImpl(ConfigService configService) {
        this.configService = configService;
    }

    @Override
    public int calculateScore(UpdateRankTask task) {
        String dimension = task.getConfig().getDimensionKey().name();
        Long giftId = task.getGiftId();
        List<LmsLeaderboardRule> rules = configService.loadScoreRule();
        return rules.stream().filter(rule ->
                        rule.getRankDimension().equals(dimension) &&
                                rule.getGiftId().equals(giftId))
                .findFirst()
                .map(LmsLeaderboardRule::getValue)
                .orElse(0);
    }
}
