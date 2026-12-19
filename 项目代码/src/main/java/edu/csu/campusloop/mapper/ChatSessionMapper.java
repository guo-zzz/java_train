package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatSession;
import edu.csu.campusloop.vo.ChatSummary;
import edu.csu.campusloop.vo.ChatView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ChatSessionMapper {
    ChatSession findById(@Param("id") Integer id);
    int insert(ChatSession row);

    ChatSession findByPair(@Param("contextType") String contextType,
                           @Param("contextId") Integer contextId,
                           @Param("userLowId") Integer userLowId,
                           @Param("userHighId") Integer userHighId);
    ChatSession findByPairForUpdate(@Param("contextType") String contextType,
                                    @Param("contextId") Integer contextId,
                                    @Param("userLowId") Integer userLowId,
                                    @Param("userHighId") Integer userHighId);
    ChatView findViewById(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId);
    ChatView findViewByIdForShare(@Param("sessionId") Integer sessionId, @Param("userId") Integer userId);
    long countMine(@Param("userId") Integer userId);
    List<ChatSummary> findMine(@Param("userId") Integer userId,
                               @Param("offset") long offset, @Param("limit") int limit);
    int updateLastMessageAt(@Param("id") Integer id, @Param("at") LocalDateTime at);
}
