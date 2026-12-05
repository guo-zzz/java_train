package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record DepartureSummary(
    Integer listId,
    String name,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime deadline,
    Integer status,
    Integer itemCount,
    Integer authorizedCount
) {
}
