package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CourseMapper {
    Course findById(@Param("id") Integer id);
    int insert(Course row);
    java.util.List<Course> findEnabled();
}
