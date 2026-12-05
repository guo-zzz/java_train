package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {
    Review findById(@Param("id") Integer id);
    int insert(Review row);
}
