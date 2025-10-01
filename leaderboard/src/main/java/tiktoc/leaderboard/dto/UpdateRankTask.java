package tiktoc.leaderboard.dto;

import lombok.*;
import tiktoc.common.constant.RankTriggerEvent;

@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRankTask {
    // 要更新榜单配置
    private LeaderboardConfig config;
    // 事件类型
    private RankTriggerEvent eventType;
    // 触发时间
    private Long timestamp;
    // 事件相关用户
    private Long memberId;
    // 事件相关主播
    private Long broadcaster;
    // 事件相关分区
    private Long partitionId;
    // 事件相关直播间
    private Long roomId;
    // 事件相关礼物
    private Long giftId;
    // 场次
    private Long sessionId;
    // 幂等key
    private String idempotencyKey;
}
