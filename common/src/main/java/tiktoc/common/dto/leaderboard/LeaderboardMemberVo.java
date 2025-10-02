package tiktoc.common.dto.leaderboard;

import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, property = "@class")
public record LeaderboardMemberVo(Long id, String name, Integer score, Integer rank) {
}
