package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatBlock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatBlockMapper {
    ChatBlock findById(@Param("id") Integer id);
    int insert(ChatBlock row);
}
