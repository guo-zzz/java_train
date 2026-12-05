package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SkillInvitation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SkillInvitationMapper {
    SkillInvitation findById(@Param("id") Integer id);
    int insert(SkillInvitation row);
}
