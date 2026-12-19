package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DemandView(
    Integer demandId,
    Integer demandType,
    Integer courseId,
    String title,
    String specKey,
    String campus,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime deadline,
    Integer status,
    String requesterAlias,
    Integer categoryId,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal budgetMin,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal budgetMax,
    String accessoryHint,
    String description,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
    String auditRemark
) {
}
