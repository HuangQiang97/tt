package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.PmsPostCounter;
import tiktoc.mbg.model.PmsPostCounterExample;

import java.util.List;

public interface PmsPostCounterMapper {
    long countByExample(PmsPostCounterExample example);

    int deleteByExample(PmsPostCounterExample example);

    int deleteByPrimaryKey(Long id);

    int insert(PmsPostCounter row);

    int insertSelective(PmsPostCounter row);

    List<PmsPostCounter> selectByExample(PmsPostCounterExample example);

    PmsPostCounter selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") PmsPostCounter row, @Param("example") PmsPostCounterExample example);

    int updateByExample(@Param("row") PmsPostCounter row, @Param("example") PmsPostCounterExample example);

    int updateByPrimaryKeySelective(PmsPostCounter row);

    int updateByPrimaryKey(PmsPostCounter row);
}