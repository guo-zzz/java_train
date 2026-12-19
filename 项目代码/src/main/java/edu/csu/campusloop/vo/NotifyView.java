package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record NotifyView(
    Integer notifyId,
    String notifyType,
    String title,
    String content,
    String bizType,
    Integer bizId,
    boolean isRead,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
