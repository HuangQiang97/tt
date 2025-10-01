package tiktoc.mbg.mapper;

import org.apache.ibatis.annotations.Param;
import tiktoc.mbg.model.UmsMemberRoleRelation;

public interface UmsMemberRoleRelationMapper {
    UmsMemberRoleRelation selectByMemberId(@Param("id") Long id);

    int insert(UmsMemberRoleRelation relation);
}