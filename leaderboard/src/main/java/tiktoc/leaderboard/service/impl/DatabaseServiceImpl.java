package tiktoc.leaderboard.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.RankDimension;
import tiktoc.common.constant.RankEntry;
import tiktoc.common.constant.RankTimeGranularity;
import tiktoc.common.constant.RankTriggerEvent;
import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.service.DatabaseService;
import tiktoc.mbg.mapper.LmsLeaderboardConfigMapper;
import tiktoc.mbg.mapper.LmsLeaderboardDataMapper;
import tiktoc.mbg.mapper.LmsLeaderboardRuleMapper;
import tiktoc.mbg.mapper.UmsMemberMapper;
import tiktoc.mbg.model.*;

import java.util.*;

@Service
public class DatabaseServiceImpl implements DatabaseService {
    private final LmsLeaderboardConfigMapper configMapper;
    private final LmsLeaderboardRuleMapper ruleMapper;

    private final LmsLeaderboardDataMapper dataMapper;
    private final UmsMemberMapper memberMapper;

    @Autowired
    public DatabaseServiceImpl(LmsLeaderboardConfigMapper configMapper,
                               LmsLeaderboardDataMapper dataMapper,
                               UmsMemberMapper memberMapper,
                               LmsLeaderboardRuleMapper ruleMapper) {
        this.configMapper = configMapper;
        this.dataMapper = dataMapper;
        this.memberMapper = memberMapper;
        this.ruleMapper = ruleMapper;
    }

    @Override
    public List<LeaderboardConfig> loadConfig() {
        LmsLeaderboardConfigExample example = new LmsLeaderboardConfigExample();
        // 榜单配置全量查询
        example.createCriteria();
        List<LeaderboardConfig> configs = new ArrayList<>();
        for (LmsLeaderboardConfig lmsLeaderboardConfig : configMapper.selectByExample(example)) {
            // 转化为通用配置对象
            LeaderboardConfig config = new LeaderboardConfig();
            // 主键id
            config.setId(lmsLeaderboardConfig.getId());
            // 榜单id
            config.setRankId(lmsLeaderboardConfig.getRankId());
            // 榜单名称
            config.setRankName(lmsLeaderboardConfig.getRankName());
            // 榜单成员
            config.setEntityType(RankEntry.valueOf(lmsLeaderboardConfig.getEntityType()));
            // 触发更新事件
            Set<RankTriggerEvent> triggerEvents = new HashSet<>();
            for (String s : lmsLeaderboardConfig.getTriggerEvents().split("/")) {
                triggerEvents.add(RankTriggerEvent.valueOf(s));
            }
            config.setTriggerEvents(triggerEvents);
            // 单一维度键（不是列表）
            RankDimension dimensionKey = RankDimension.valueOf(lmsLeaderboardConfig.getDimensionKey());
            config.setDimensionKey(dimensionKey);
            // 时间粒度
            Set<RankTimeGranularity> timeGranularity = new HashSet<>();
            for (String s : lmsLeaderboardConfig.getTimeGranularities().split("/")) {
                timeGranularity.add(RankTimeGranularity.valueOf(s));
            }
            config.setTimeGranularity(timeGranularity);
            configs.add(config);
        }
        return configs;
    }

    @Override
    public List<LmsLeaderboardRule> loadScoreRule() {
        LmsLeaderboardRuleExample example = new LmsLeaderboardRuleExample();
        // 榜单配置全量查询
        example.createCriteria();
        return ruleMapper.selectByExample(example);
    }

    @Override
    public List<LmsLeaderboardData> loadLeaderBoardData(String rankId, String subRankKey) {
        LmsLeaderboardDataExample example = new LmsLeaderboardDataExample();
        example.createCriteria().andSubRankKeyEqualTo(subRankKey).andRankIdEqualTo(rankId);
        List<LmsLeaderboardData> leaderboardData = dataMapper.selectByExample(example);
        // 按分数倒序排序
        leaderboardData.sort(Comparator.comparing(LmsLeaderboardData::getScore).reversed());
        return leaderboardData;
    }

    @Override
    public void updateLeaderBoardData(List<LmsLeaderboardData> leaderboardDataList) {
        for (LmsLeaderboardData data : leaderboardDataList) {
            LmsLeaderboardDataExample example = new LmsLeaderboardDataExample();
            example.createCriteria()
                    .andRankIdEqualTo(data.getRankId())
                    .andSubRankKeyEqualTo(data.getSubRankKey())
                    .andEntityIdEqualTo(data.getEntityId());
            List<LmsLeaderboardData> existingData = dataMapper.selectByExample(example);
            if (existingData.isEmpty()) {
                dataMapper.insert(data);
            } else {
                dataMapper.updateByExampleSelective(data, example);
            }
        }
    }

    @Override
    public UmsMember loadEntity(Long memberId) {
        UmsMemberExample example = new UmsMemberExample();
        example.createCriteria().andIdEqualTo(memberId);
        return memberMapper.selectByExample(example).getFirst();
    }
}
