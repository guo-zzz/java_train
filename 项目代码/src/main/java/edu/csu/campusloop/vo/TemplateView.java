package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record TemplateView(
    Integer templateId,
    String name,
    String title,
    Integer categoryId,
    Integer courseId,
    String specKey,
    String accessoryHint,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime checkedAt,
    Integer status
) {
}
