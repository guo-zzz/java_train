package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record ReportSummary(
    Integer reportId,
    String targetType,
    Integer targetId,
    String reason,
    Integer status,
    boolean handlerAssigned,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
