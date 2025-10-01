package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.VmsVideo;
import tiktoc.mbg.model.VmsVideoExample;

import java.util.List;

public interface VmsVideoMapper {
    long countByExample(VmsVideoExample example);

    int deleteByExample(VmsVideoExample example);

    int deleteByPrimaryKey(Long id);

    int insert(VmsVideo row);

    int insertSelective(VmsVideo row);

    List<VmsVideo> selectByExample(VmsVideoExample example);

    VmsVideo selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") VmsVideo row, @Param("example") VmsVideoExample example);

    int updateByExample(@Param("row") VmsVideo row, @Param("example") VmsVideoExample example);

    int updateByPrimaryKeySelective(VmsVideo row);

    int updateByPrimaryKey(VmsVideo row);
}