package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.MmsBulletMessage;
import tiktoc.mbg.model.MmsBulletMessageExample;

import java.util.List;

public interface MmsBulletMessageMapper {
    long countByExample(MmsBulletMessageExample example);

    int deleteByExample(MmsBulletMessageExample example);

    int insert(MmsBulletMessage row);

    int insertSelective(MmsBulletMessage row);

    List<MmsBulletMessage> selectByExample(MmsBulletMessageExample example);

    int updateByExampleSelective(@Param("row") MmsBulletMessage row, @Param("example") MmsBulletMessageExample example);

    int updateByExample(@Param("row") MmsBulletMessage row, @Param("example") MmsBulletMessageExample example);
}