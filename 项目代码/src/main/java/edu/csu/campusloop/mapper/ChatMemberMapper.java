package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMemberMapper {
    ChatMember findById(@Param("id") Integer id);
    int insert(ChatMember row);

    boolean hasMember(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId);

    /** 证据输出只回会话内代号，不回真实 userId。 */
    String findAlias(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId);

    int updateLastRead(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId,
                       @Param("lastReadMessageId") Integer lastReadMessageId);
}
