package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.UmsFollowing;
import tiktoc.mbg.model.UmsFollowingExample;

import java.util.List;

public interface UmsFollowingMapper {
    long countByExample(UmsFollowingExample example);

    int deleteByExample(UmsFollowingExample example);

    int deleteByPrimaryKey(String id);

    int insert(UmsFollowing row);

    int insertSelective(UmsFollowing row);

    List<UmsFollowing> selectByExample(UmsFollowingExample example);

    UmsFollowing selectByPrimaryKey(String id);

    int updateByExampleSelective(@Param("row") UmsFollowing row, @Param("example") UmsFollowingExample example);

    int updateByExample(@Param("row") UmsFollowing row, @Param("example") UmsFollowingExample example);

    int updateByPrimaryKeySelective(UmsFollowing row);

    int updateByPrimaryKey(UmsFollowing row);
}