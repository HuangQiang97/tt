package tiktoc.leaderboard.service.impl;

import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tiktoc.common.constant.RankDimension;
import tiktoc.common.constant.RankEntry;
import tiktoc.common.constant.RankTimeGranularity;
import tiktoc.common.constant.RankTriggerEvent;
import tiktoc.common.dto.post.ZSetMember;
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
    private final UmsMemberMapper memberMapper;
    private final SqlSessionTemplate kvSqlSessionTemplate;
    private final SqlSessionTemplate relationSqlSessionTemplate;


    @Autowired
    public DatabaseServiceImpl(LmsLeaderboardConfigMapper configMapper,
                               UmsMemberMapper memberMapper,
                               LmsLeaderboardRuleMapper ruleMapper,
                               @Qualifier("kvSqlSessionTemplate") SqlSessionTemplate kvSqlSessionTemplate,
                               @Qualifier("relationSqlSessionTemplate") SqlSessionTemplate relationSqlSessionTemplate) {
        this.relationSqlSessionTemplate = relationSqlSessionTemplate;
        this.configMapper = configMapper;
        this.memberMapper = memberMapper;
        this.ruleMapper = ruleMapper;
        this.kvSqlSessionTemplate = kvSqlSessionTemplate;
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
            RankDimension dimensionKey = RankDimension.valueOf(lmsLeaderboardConfig.getDimensionKeys());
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
        // 使用kv数据源
        LmsLeaderboardDataMapper dataMapper = kvSqlSessionTemplate.getMapper(LmsLeaderboardDataMapper.class);
        LmsLeaderboardDataExample example = new LmsLeaderboardDataExample();
        example.createCriteria().andSubRankKeyEqualTo(subRankKey).andRankIdEqualTo(rankId);
        List<LmsLeaderboardData> leaderboardData = dataMapper.selectByExample(example);
        // 按分数倒序排序
        leaderboardData.sort(Comparator.comparing(LmsLeaderboardData::getScore).reversed());
        return leaderboardData;
    }


    @Override
    public UmsMember loadMember(Long memberId) {
        UmsMemberExample example = new UmsMemberExample();
        example.createCriteria().andIdEqualTo(memberId);
        List<UmsMember> members = memberMapper.selectByExample(example);
        if (members.isEmpty()) {
            return null;
        }
        return members.getFirst();
    }

    @Override
    @Transactional(transactionManager = "kvTransactionManager")
    public void incrementScores(String rankId, String subRankKey, Map<Long, Double> scoreIncrements) {
        // 批量过滤0并构造参数
        if (scoreIncrements == null || scoreIncrements.isEmpty()) {
            return;
        }
        List<ScoreParam> items = new ArrayList<>(scoreIncrements.size());
        for (Map.Entry<Long, Double> e : scoreIncrements.entrySet()) {
            Double inc = e.getValue();
            if (inc != null && inc > 0) {
                items.add(new ScoreParam(e.getKey(), inc));
            }
        }
        if (items.isEmpty()) {
            return;
        }
        LmsLeaderboardDataMapper dataMapper = kvSqlSessionTemplate.getMapper(LmsLeaderboardDataMapper.class);
        Date updateTime = new Date();
        // 批量 UPSERT
        dataMapper.batchIncrementScoreOrInsert(rankId, subRankKey, items, updateTime);
    }


    @Override
    @Transactional(transactionManager = "kvTransactionManager")
    public void batchUpdateOrInsert(String rankId, String subRankKey, List<ZSetMember> zSetMembers) {
        // 批量过滤0并构造参数
        if (zSetMembers == null || zSetMembers.isEmpty()) {
            return;
        }
        List<ScoreParam> items = new ArrayList<>(zSetMembers.size());
        for (ZSetMember e : zSetMembers) {
            Double score = e.getScore();
            if (score != null && score > 0) {
                items.add(new ScoreParam(e.getValue(), score));
            }
        }
        if (items.isEmpty()) {
            return;
        }
        LmsLeaderboardDataMapper dataMapper = kvSqlSessionTemplate.getMapper(LmsLeaderboardDataMapper.class);
        Date updateTime = new Date();
        // 批量 update
        dataMapper.batchUpdateScoreOrInsert(rankId, subRankKey, items, updateTime);
    }

    @Override
    public List<LmsLeaderboardData> loadEntities(String rankId, String subRankKey, List<Long> entityIds) {
        if (entityIds == null || entityIds.isEmpty()) {
            return Collections.emptyList();
        }
        LmsLeaderboardDataMapper dataMapper = kvSqlSessionTemplate.getMapper(LmsLeaderboardDataMapper.class);
        LmsLeaderboardDataExample example = new LmsLeaderboardDataExample();
        example.createCriteria()
                .andRankIdEqualTo(rankId)
                .andSubRankKeyEqualTo(subRankKey)
                .andEntityIdIn(entityIds);
        return dataMapper.selectByExample(example);
    }
}

