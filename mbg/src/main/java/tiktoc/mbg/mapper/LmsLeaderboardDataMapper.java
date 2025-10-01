package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.LmsLeaderboardData;
import tiktoc.mbg.model.LmsLeaderboardDataExample;

import java.util.List;

public interface LmsLeaderboardDataMapper {
    long countByExample(LmsLeaderboardDataExample example);

    int deleteByExample(LmsLeaderboardDataExample example);

    int deleteByPrimaryKey(Long id);

    int insert(LmsLeaderboardData row);

    int insertSelective(LmsLeaderboardData row);

    List<LmsLeaderboardData> selectByExample(LmsLeaderboardDataExample example);

    LmsLeaderboardData selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") LmsLeaderboardData row, @Param("example") LmsLeaderboardDataExample example);

    int updateByExample(@Param("row") LmsLeaderboardData row, @Param("example") LmsLeaderboardDataExample example);

    int updateByPrimaryKeySelective(LmsLeaderboardData row);

    int updateByPrimaryKey(LmsLeaderboardData row);
}