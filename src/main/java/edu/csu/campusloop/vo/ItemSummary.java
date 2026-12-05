package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ItemSummary(
    Integer itemId,
    String title,
    String cover,
    String conditionLevel,
    String conditionLabel,
    String tradeMode,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
    String expectItem,
    String campus,
    Integer status,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
