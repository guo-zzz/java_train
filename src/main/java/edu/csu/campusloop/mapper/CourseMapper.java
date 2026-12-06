package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CourseMapper {
    Course findById(@Param("id") Integer id);
    int insert(Course row);
    java.util.List<Course> findEnabled();

    /** 判重：uk_course_code 不含 is_deleted，停用过的编码同样占用唯一键。 */
    Course findByCode(@Param("code") String code);

    Course findForUpdate(@Param("id") Integer id);

    int update(Course row);

    /** F12 课程维护列表：关键字匹配名称或课程编码，状态可选。 */
    java.util.List<Course> findList(@Param("keyword") String keyword, @Param("status") Integer status);
}
