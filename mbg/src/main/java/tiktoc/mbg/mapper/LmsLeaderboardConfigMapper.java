package tiktoc.mbg.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.LmsLeaderboardConfig;
import tiktoc.mbg.model.LmsLeaderboardConfigExample;

public interface LmsLeaderboardConfigMapper {
    long countByExample(LmsLeaderboardConfigExample example);

    int deleteByExample(LmsLeaderboardConfigExample example);

    int deleteByPrimaryKey(Long id);

    int insert(LmsLeaderboardConfig row);

    int insertSelective(LmsLeaderboardConfig row);

    List<LmsLeaderboardConfig> selectByExample(LmsLeaderboardConfigExample example);

    LmsLeaderboardConfig selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") LmsLeaderboardConfig row, @Param("example") LmsLeaderboardConfigExample example);

    int updateByExample(@Param("row") LmsLeaderboardConfig row, @Param("example") LmsLeaderboardConfigExample example);

    int updateByPrimaryKeySelective(LmsLeaderboardConfig row);

    int updateByPrimaryKey(LmsLeaderboardConfig row);
}