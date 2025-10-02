package tiktoc.leaderboard.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.RankDimension;
import tiktoc.common.constant.RankEntry;
import tiktoc.common.constant.RankTimeGranularity;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.exception.ApiException;
import tiktoc.leaderboard.dao.RankUpdateEventProvider;
import tiktoc.leaderboard.dto.LeaderboardConfig;
import tiktoc.leaderboard.dto.RankUpdateEvent;
import tiktoc.leaderboard.dto.SendGiftEvent;
import tiktoc.leaderboard.dto.UpdateRankTask;
import tiktoc.leaderboard.service.CalculationScoreService;
import tiktoc.leaderboard.service.ConfigService;
import tiktoc.leaderboard.service.SendGiftService;
import tiktoc.leaderboard.util.TimestampConverter;

import java.util.List;

/**
 * 触发更新关联榜单
 */
@Slf4j
@Service
public class SendGiftServiceImpl implements SendGiftService {
    private final ConfigService configService;
    private final CalculationScoreService calculationScoreService;
    private final RankUpdateEventProvider rankUpdateEventProvider;

    @Autowired
    public SendGiftServiceImpl(ConfigService configService,
                               CalculationScoreService calculationScoreService,
                               RankUpdateEventProvider rankUpdateEventProvider) {
        this.configService = configService;
        this.calculationScoreService = calculationScoreService;
        this.rankUpdateEventProvider = rankUpdateEventProvider;
    }

    /**
     * 构建子榜单key
     */
    private static String buildSubKey(Long timestamp, RankTimeGranularity granularity, String scopeKey, Long sessionId) {
        String subRankKey = scopeKey + ":";
        if (granularity == RankTimeGranularity.DAILY) {
            // 日榜
            subRankKey += TimestampConverter.toYearMonthDay(timestamp);
        } else if (granularity == RankTimeGranularity.WEEKLY) {
            // 周榜
            subRankKey += TimestampConverter.toYearAndWeek(timestamp);
        } else if (granularity == RankTimeGranularity.MONTHLY) {
            // 月榜
            subRankKey += TimestampConverter.toYearAndMonth(timestamp);
        } else if (granularity == RankTimeGranularity.SESSION) {
            // 场次
            subRankKey += sessionId;
        }
        return subRankKey;
    }

    /**
     * 构建子榜单范围key
     */
    private static String buildScopeKey(UpdateRankTask task, RankDimension dimensionKey) {
        String scopeKey = "";
        if (dimensionKey == RankDimension.OVERALL) {
            // 全局榜单
            scopeKey = RankDimension.OVERALL.name();
        } else if (dimensionKey == RankDimension.PARTITION) {
            // 分区榜单
            scopeKey = RankDimension.PARTITION.name() + ":" + task.getPartitionId();
        } else if (dimensionKey == RankDimension.BROADCASTER) {
            // 主播榜单
            scopeKey = RankDimension.BROADCASTER.name() + ":" + task.getBroadcaster();
        }
        return scopeKey;
    }

    @Override
    public void updateRankToType(SendGiftEvent req) {
        if (req == null) {
            throw new ApiException(ResultCode.ILLEGAL_PARAMETER);
        }

        try {
            // 加载榜单配置
            List<LeaderboardConfig> configs = configService.loadConfig();
            // 根据事件类型过滤出需要更新的榜单
            List<LeaderboardConfig> targetConfigs = configs.stream()
                    .filter(config -> config.getTriggerEvents().contains(req.getEventType()))
                    .toList();
            if (targetConfigs.isEmpty()) {
                throw new ApiException(ResultCode.LEADERBOARD_CONFIG_NOT_FOUND);
            }
            // 为每个榜单大类开启虚拟线程异步处理
            for (LeaderboardConfig config : targetConfigs) {
                Thread.ofVirtual().start(() -> {
                    try {
                        // 调用更新大类下全部子榜单排名的服务
                        updateRank(new UpdateRankTask(
                                config,
                                req.getEventType(),
                                req.getTimestamp(),
                                req.getMemberId(),
                                req.getBroadcasterId(),
                                req.getPartitionId(),
                                req.getRoomId(),
                                req.getGiftId(),
                                req.getSessionId(),
                                req.getIdempotencyKey()
                        ));
                    } catch (Exception e) {
                        log.error("Failed to update rank for config: {}, event: {}", config.getRankId(), req, e);
                    }
                });
            }
        } catch (Exception e) {
            log.error("Failed to process gift event: {}", req, e);
            throw e;
        }
    }

    /**
     * 更新大类下全部子榜单排名
     */
    private void updateRank(UpdateRankTask task) {
        if (task == null || task.getConfig() == null) {
            log.warn("Invalid update rank task: {}", task);
            return;
        }

        try {
            LeaderboardConfig config = task.getConfig();
            // 子榜单扩展维度key
            String scopeKey = buildScopeKey(task, config.getDimensionKey());
            // 计算该礼物在当前榜单下分数
            int score = calculationScoreService.calculateScore(task);
            if (score <= 0) {
                // 忽略无积分变动
                return;
            }
            // 时间扩展维度
            for (RankTimeGranularity granularity : config.getTimeGranularity()) {
                String subRankKey = buildSubKey(task.getTimestamp(), granularity, scopeKey, task.getSessionId());
                RankUpdateEvent event = null;
                if (task.getConfig().getEntityType() == RankEntry.BROADCASTER) {
                    // 主播榜单，榜单成员是用户，更新用户在该主播的榜单排名
                    event = new RankUpdateEvent(
                            config.getRankId(),
                            subRankKey,
                            task.getBroadcaster(),
                            score);
                } else if (task.getConfig().getEntityType() == RankEntry.MEMBER) {
                    // 用户榜单，榜单成员是用户，更新用户在该榜单的排名
                    event = new RankUpdateEvent(
                            config.getRankId(),
                            subRankKey,
                            task.getMemberId(),
                            score);
                }
                // MQ异步更新
                if (event != null) {
                    rankUpdateEventProvider.send(event);
                }
            }

        } catch (Exception e) {
            log.error("Failed to update rank for task: {}", task, e);
            throw e;
        }
    }
}
