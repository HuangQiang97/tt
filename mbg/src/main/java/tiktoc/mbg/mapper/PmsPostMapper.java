package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.PmsPost;
import tiktoc.mbg.model.PmsPostExample;

import java.util.List;

public interface PmsPostMapper {
    long countByExample(PmsPostExample example);

    int deleteByExample(PmsPostExample example);

    int deleteByPrimaryKey(Long id);

    int insert(PmsPost row);

    int insertSelective(PmsPost row);

    List<PmsPost> selectByExampleWithBLOBs(PmsPostExample example);

    List<PmsPost> selectByExample(PmsPostExample example);

    PmsPost selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") PmsPost row, @Param("example") PmsPostExample example);

    int updateByExampleWithBLOBs(@Param("row") PmsPost row, @Param("example") PmsPostExample example);

    int updateByExample(@Param("row") PmsPost row, @Param("example") PmsPostExample example);

    int updateByPrimaryKeySelective(PmsPost row);

    int updateByPrimaryKeyWithBLOBs(PmsPost row);

    int updateByPrimaryKey(PmsPost row);
}