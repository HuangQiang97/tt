package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.UmsFollowed;
import tiktoc.mbg.model.UmsFollowedExample;

import java.util.List;

public interface UmsFollowedMapper {
    long countByExample(UmsFollowedExample example);

    int deleteByExample(UmsFollowedExample example);

    int deleteByPrimaryKey(String id);

    int insert(UmsFollowed row);

    int insertSelective(UmsFollowed row);

    List<UmsFollowed> selectByExample(UmsFollowedExample example);

    UmsFollowed selectByPrimaryKey(String id);

    int updateByExampleSelective(@Param("row") UmsFollowed row, @Param("example") UmsFollowedExample example);

    int updateByExample(@Param("row") UmsFollowed row, @Param("example") UmsFollowedExample example);

    int updateByPrimaryKeySelective(UmsFollowed row);

    int updateByPrimaryKey(UmsFollowed row);
}