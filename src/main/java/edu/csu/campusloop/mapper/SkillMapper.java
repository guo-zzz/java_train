package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Skill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SkillMapper {
    Skill findById(@Param("id") Integer id);
    int insert(Skill row);
}
