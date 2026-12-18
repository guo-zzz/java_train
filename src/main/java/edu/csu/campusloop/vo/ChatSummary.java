package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatSummary(
    Integer sessionId,
    String myAlias,
    String peerAlias,
    boolean verified,
    String contextTitle,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastMessageAt,
    Integer unreadCount,
    boolean blockedByMe
) {
}
