package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Club;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ClubMapper {
    Club findById(@Param("id") Integer id);
    int insert(Club row);

    Club findForUpdate(@Param("id") Integer id);
    String historicalName(@Param("id") Integer id);
}
