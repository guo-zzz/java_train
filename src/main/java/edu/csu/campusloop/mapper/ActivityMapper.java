package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ActivityMapper {
    Activity findById(@Param("id") Integer id);
    int insert(Activity row);
}
