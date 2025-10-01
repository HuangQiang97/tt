package tiktoc.leaderboard.dto;

import lombok.*;

/**
 * 榜单更新事件
 */
@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class RankUpdateEvent {
    // 榜单标识
    private String rankId;
    // 子榜单标识
    private String subRankKey;
    // 成员标识
    private Long entry;
    // 成员增量分数
    private Integer score;

    /**
     * 完整榜单key
     */
    public String getLeaderboardKey() {
        return rankId + ":" + subRankKey;
    }
}
