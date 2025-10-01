package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.VmsVideoResolution;
import tiktoc.mbg.model.VmsVideoResolutionExample;

import java.util.List;

public interface VmsVideoResolutionMapper {
    long countByExample(VmsVideoResolutionExample example);

    int deleteByExample(VmsVideoResolutionExample example);

    int deleteByPrimaryKey(Long id);

    int insert(VmsVideoResolution row);

    int insertSelective(VmsVideoResolution row);

    List<VmsVideoResolution> selectByExample(VmsVideoResolutionExample example);

    VmsVideoResolution selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") VmsVideoResolution row, @Param("example") VmsVideoResolutionExample example);

    int updateByExample(@Param("row") VmsVideoResolution row, @Param("example") VmsVideoResolutionExample example);

    int updateByPrimaryKeySelective(VmsVideoResolution row);

    int updateByPrimaryKey(VmsVideoResolution row);
}