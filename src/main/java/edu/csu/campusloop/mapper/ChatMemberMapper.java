package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMemberMapper {
    ChatMember findById(@Param("id") Integer id);
    int insert(ChatMember row);

    boolean hasMember(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId);
}
