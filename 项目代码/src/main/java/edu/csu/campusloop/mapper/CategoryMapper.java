package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CategoryMapper {
    Category findById(@Param("id") Integer id);
    int insert(Category row);
    java.util.List<Category> findEnabled();
}
