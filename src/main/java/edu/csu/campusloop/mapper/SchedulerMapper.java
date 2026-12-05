package edu.csu.campusloop.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SchedulerMapper {
    Integer tryLock(@Param("name") String name);
    Integer release(@Param("name") String name);
}
