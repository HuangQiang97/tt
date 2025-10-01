package tiktoc.leaderboard.service.impl;

import com.jd.platform.hotkey.client.callback.JdHotKeyStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.mbg.model.LmsLeaderboardRule;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ConfigServiceImpl implements ConfigService {

    private final DatabaseService databaseService;

    @Autowired
    public ConfigServiceImpl(DatabaseService databaseService) {
        this.databaseService = databaseService;
    }

    @Override
    public List<LeaderboardConfig> loadConfig() {
        String cacheKey = CacheKeyPrefix.LEADERBOARD_CONFIG_PREDIX;

        // 优先从本地缓存获取
        List<LeaderboardConfig> configs = getConfigFromLocalCache(cacheKey);
        if (!configs.isEmpty()) {
            return configs;
        }

        // 从数据库加载并缓存到本地
        configs = databaseService.loadConfig();
        if (configs == null) {
            configs = List.of();
        }
        JdHotKeyStore.forceSet(cacheKey, configs);
        return configs;
    }

    /**
     * 从本地缓存获取配置
     */
    private List<LeaderboardConfig> getConfigFromLocalCache(String cacheKey) {
        Object configObject = JdHotKeyStore.getValue(cacheKey);
        if (!(configObject instanceof List<?> configList) || configList.isEmpty()) {
            return Collections.emptyList();
        }

        return configList.stream()
                .filter(LeaderboardConfig.class::isInstance)
                .map(LeaderboardConfig.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<LmsLeaderboardRule> loadScoreRule() {
        String cacheKey = CacheKeyPrefix.LEADERBOARD_RULE_PREDIX;

        // 优先从本地缓存获取
        List<LmsLeaderboardRule> rules = getRuleFromLocalCache(cacheKey);
        if (!rules.isEmpty()) {
            return rules;
        }

        // 从数据库加载并缓存到本地
        rules = databaseService.loadScoreRule();
        if (rules == null) {
            rules = List.of();
        }
        JdHotKeyStore.forceSet(cacheKey, rules);
        return rules;
    }

    /**
     * 从本地缓存获取分数规则配置
     */
    private List<LmsLeaderboardRule> getRuleFromLocalCache(String cacheKey) {
        Object ruleObject = JdHotKeyStore.getValue(cacheKey);
        if (!(ruleObject instanceof List<?> ruleList) || ruleList.isEmpty()) {
            return Collections.emptyList();
        }

        return ruleList.stream()
                .filter(LmsLeaderboardRule.class::isInstance)
                .map(LmsLeaderboardRule.class::cast)
                .collect(Collectors.toList());
    }


}
