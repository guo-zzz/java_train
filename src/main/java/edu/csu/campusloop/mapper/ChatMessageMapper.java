package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatMessage;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatMessageMapper {
    ChatMessage findById(@Param("id") Integer id);
    int insert(ChatMessage row);

    /** 举报证据读取：只按举报登记的 ID 取，sessionId 非空时再收窄到一个会话。 */
    List<ChatMessage> findByIds(@Param("sessionId") Integer sessionId, @Param("ids") List<Integer> ids);
}
