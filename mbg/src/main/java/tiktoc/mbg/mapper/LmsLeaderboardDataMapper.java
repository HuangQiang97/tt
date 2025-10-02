package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.LmsLeaderboardData;
import tiktoc.mbg.model.LmsLeaderboardDataExample;
import tiktoc.mbg.model.ScoreIncrementParam;

import java.util.List;

public interface LmsLeaderboardDataMapper {
    long countByExample(LmsLeaderboardDataExample example);

    int deleteByExample(LmsLeaderboardDataExample example);

    int deleteByPrimaryKey(@Param("rankId") String rankId, @Param("subRankKey") String subRankKey, @Param("entityId") Long entityId);

    int insert(LmsLeaderboardData row);

    int insertSelective(LmsLeaderboardData row);

    List<LmsLeaderboardData> selectByExample(LmsLeaderboardDataExample example);

    LmsLeaderboardData selectByPrimaryKey(@Param("rankId") String rankId, @Param("subRankKey") String subRankKey, @Param("entityId") Long entityId);

    int updateByExampleSelective(@Param("row") LmsLeaderboardData row, @Param("example") LmsLeaderboardDataExample example);

    int updateByExample(@Param("row") LmsLeaderboardData row, @Param("example") LmsLeaderboardDataExample example);

    int updateByPrimaryKeySelective(LmsLeaderboardData row);

    int updateByPrimaryKey(LmsLeaderboardData row);

    // 原子单条增量（需要 (rank_id, sub_rank_key, entity_id) 唯一约束）
    int incrementScoreOrInsert(@Param("rankId") String rankId,
                               @Param("subRankKey") String subRankKey,
                               @Param("entityId") Long entityId,
                               @Param("scoreIncrement") Long scoreIncrement,
                               @Param("updateTime") java.util.Date updateTime);

    // 批量原子增量（单条 INSERT ... ON DUPLICATE KEY UPDATE）
    int batchIncrementScoreOrInsert(@Param("rankId") String rankId,
                                    @Param("subRankKey") String subRankKey,
                                    @Param("items") List<ScoreIncrementParam> items,
                                    @Param("updateTime") java.util.Date updateTime);
}