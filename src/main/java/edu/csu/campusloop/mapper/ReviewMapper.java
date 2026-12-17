package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {
    Review findById(@Param("id") Integer id);
    int insert(Review row);

    boolean submitted(@Param("uid") Integer uid, @Param("order") Integer order, @Param("group") Integer group);

    long total(@Param("id") Integer id);

    java.util.List<Review> received(@Param("id") Integer id, @Param("offset") long offset, @Param("limit") Integer limit);
}
