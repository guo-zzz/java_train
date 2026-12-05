package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SwapGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SwapGroupMapper {
    SwapGroup findById(@Param("id") Integer id);
    int insert(SwapGroup row);
}
