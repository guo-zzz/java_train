package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record CreditLogView(
    Integer creditLogId,
    Integer delta,
    Integer balanceAfter,
    String reason,
    String bizType,
    Integer bizId,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
