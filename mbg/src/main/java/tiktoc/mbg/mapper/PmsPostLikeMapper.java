package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.PmsPostLike;
import tiktoc.mbg.model.PmsPostLikeExample;

import java.util.List;

public interface PmsPostLikeMapper {
    long countByExample(PmsPostLikeExample example);

    int deleteByExample(PmsPostLikeExample example);

    int deleteByPrimaryKey(String id);

    int insert(PmsPostLike row);

    int insertSelective(PmsPostLike row);

    List<PmsPostLike> selectByExample(PmsPostLikeExample example);

    PmsPostLike selectByPrimaryKey(String id);

    int updateByExampleSelective(@Param("row") PmsPostLike row, @Param("example") PmsPostLikeExample example);

    int updateByExample(@Param("row") PmsPostLike row, @Param("example") PmsPostLikeExample example);

    int updateByPrimaryKeySelective(PmsPostLike row);

    int updateByPrimaryKey(PmsPostLike row);
}