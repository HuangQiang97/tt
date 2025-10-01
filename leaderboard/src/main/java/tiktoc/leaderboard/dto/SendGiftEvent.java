package tiktoc.leaderboard.dto;

import lombok.*;
import tiktoc.common.constant.RankTriggerEvent;

/**
 * 送礼物事件
 */
@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class SendGiftEvent {
    // 事件类型
    private RankTriggerEvent eventType;
    // 事件时间戳
    private Long timestamp;
    // 送礼物用户
    private Long memberId;
    // 收到礼物的主播用户
    private Long broadcasterId;
    // 收到礼物的主播用户所在分区
    private Long partitionId;
    // 收到礼物的主播用户的直播间
    private Long roomId;
    // 礼物标识
    private Long giftId;
    // 幂等键
    private String idempotencyKey;
    // 场次
    private Long sessionId;
}
