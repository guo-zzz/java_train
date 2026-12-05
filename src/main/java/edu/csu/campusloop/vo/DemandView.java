package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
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
    String requesterAlias
) {
}
