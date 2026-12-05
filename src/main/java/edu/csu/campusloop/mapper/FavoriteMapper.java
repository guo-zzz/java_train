package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Favorite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FavoriteMapper {
    Favorite findById(@Param("id") Integer id);
    int insert(Favorite row);
}
