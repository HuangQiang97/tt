package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.MmsBulletMessageShow;
import tiktoc.mbg.model.MmsBulletMessageShowExample;

import java.util.List;

public interface MmsBulletMessageShowMapper {
    long countByExample(MmsBulletMessageShowExample example);

    int deleteByExample(MmsBulletMessageShowExample example);

    int deleteByPrimaryKey(@Param("roomId") Long roomId, @Param("messageAt") Integer messageAt);

    int insert(MmsBulletMessageShow row);

    int insertSelective(MmsBulletMessageShow row);

    List<MmsBulletMessageShow> selectByExampleWithBLOBs(MmsBulletMessageShowExample example);

    List<MmsBulletMessageShow> selectByExample(MmsBulletMessageShowExample example);

    MmsBulletMessageShow selectByPrimaryKey(@Param("roomId") Long roomId, @Param("messageAt") Integer messageAt);

    int updateByExampleSelective(@Param("row") MmsBulletMessageShow row, @Param("example") MmsBulletMessageShowExample example);

    int updateByExampleWithBLOBs(@Param("row") MmsBulletMessageShow row, @Param("example") MmsBulletMessageShowExample example);

    int updateByExample(@Param("row") MmsBulletMessageShow row, @Param("example") MmsBulletMessageShowExample example);

    int updateByPrimaryKeySelective(MmsBulletMessageShow row);

    int updateByPrimaryKeyWithBLOBs(MmsBulletMessageShow row);
}