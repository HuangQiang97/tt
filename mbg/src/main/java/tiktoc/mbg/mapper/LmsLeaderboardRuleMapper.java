package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.LmsLeaderboardRule;
import tiktoc.mbg.model.LmsLeaderboardRuleExample;

import java.util.List;

public interface LmsLeaderboardRuleMapper {
    long countByExample(LmsLeaderboardRuleExample example);

    int deleteByExample(LmsLeaderboardRuleExample example);

    int deleteByPrimaryKey(Long id);

    int insert(LmsLeaderboardRule row);

    int insertSelective(LmsLeaderboardRule row);

    List<LmsLeaderboardRule> selectByExample(LmsLeaderboardRuleExample example);

    LmsLeaderboardRule selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") LmsLeaderboardRule row, @Param("example") LmsLeaderboardRuleExample example);

    int updateByExample(@Param("row") LmsLeaderboardRule row, @Param("example") LmsLeaderboardRuleExample example);

    int updateByPrimaryKeySelective(LmsLeaderboardRule row);

    int updateByPrimaryKey(LmsLeaderboardRule row);
}