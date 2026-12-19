package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record OperLogView(
    Integer logId,
    String operatorAlias,
    String operatorRole,
    String operation,
    String bizType,
    Integer bizId,
    String requestId,
    String summary,
    Integer elapsedMs,
    Integer resultCode,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
