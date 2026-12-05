package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ActivityJoin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ActivityJoinMapper {
    ActivityJoin findById(@Param("id") Integer id);
    int insert(ActivityJoin row);
}
