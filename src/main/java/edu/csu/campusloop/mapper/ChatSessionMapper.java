package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatSessionMapper {
    ChatSession findById(@Param("id") Integer id);
    int insert(ChatSession row);
}
