package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatMessage;
import edu.csu.campusloop.vo.ChatMessageView;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMessageMapper {
    ChatMessage findById(@Param("id") Integer id);
    int insert(ChatMessage row);

    /** 举报证据读取：只按举报登记的 ID 取，sessionId 非空时再收窄到一个会话。 */
    List<ChatMessage> findByIds(@Param("sessionId") Integer sessionId, @Param("ids") List<Integer> ids);

    ChatMessage findByClientMessageId(@Param("sessionId") Integer sessionId,
                                      @Param("senderId") Integer senderId,
                                      @Param("clientMessageId") String clientMessageId);
    ChatMessage findByClientMessageIdForUpdate(@Param("sessionId") Integer sessionId,
                                               @Param("senderId") Integer senderId,
                                               @Param("clientMessageId") String clientMessageId);
    ChatMessageView findViewById(@Param("id") Integer id);
    List<ChatMessageView> findAfter(@Param("sessionId") Integer sessionId,
                                    @Param("afterMessageId") Integer afterMessageId,
                                    @Param("limit") int limit);
    long countRecentBySender(@Param("senderId") Integer senderId, @Param("since") LocalDateTime since);
}
