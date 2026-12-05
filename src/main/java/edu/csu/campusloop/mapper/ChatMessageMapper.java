package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMessageMapper {
    ChatMessage findById(@Param("id") Integer id);
    int insert(ChatMessage row);
}
