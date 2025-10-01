package tiktoc.leaderboard.service;

import tiktoc.common.dto.leaderboard.LeaderboardMemberVo;

import java.util.List;

/**
 * 榜单排名展示服务接口
 */
public interface RankShowService {
    /**
     * 获取指定榜单的top成员
     */
    List<LeaderboardMemberVo> topLeader(String rankId, String subKey);

    /**
     * 获取当前用户的准确在指定榜单上前后用户
     */
    List<LeaderboardMemberVo> selfRank(Long memberId, String rankId, String subKey);

    /**
     * 获取近似排名百分比
     */
    String selfAppropriateRank(Long memberId, String rankId, String subKey);

}

