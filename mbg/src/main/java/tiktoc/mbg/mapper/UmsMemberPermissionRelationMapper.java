package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.UmsMemberPermissionRelation;

public interface UmsMemberPermissionRelationMapper {

    UmsMemberPermissionRelation selectByMemberId(@Param("id") Long id);

}