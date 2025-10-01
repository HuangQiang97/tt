package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.VmsVideoChunk;
import tiktoc.mbg.model.VmsVideoChunkExample;

import java.util.List;

public interface VmsVideoChunkMapper {
    long countByExample(VmsVideoChunkExample example);

    int deleteByExample(VmsVideoChunkExample example);

    int deleteByPrimaryKey(Long id);

    int insert(VmsVideoChunk row);

    int insertSelective(VmsVideoChunk row);

    List<VmsVideoChunk> selectByExample(VmsVideoChunkExample example);

    VmsVideoChunk selectByPrimaryKey(Long id);

    int updateByExampleSelective(@Param("row") VmsVideoChunk row, @Param("example") VmsVideoChunkExample example);

    int updateByExample(@Param("row") VmsVideoChunk row, @Param("example") VmsVideoChunkExample example);

    int updateByPrimaryKeySelective(VmsVideoChunk row);

    int updateByPrimaryKey(VmsVideoChunk row);
}