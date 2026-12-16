package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record HotDemandView(
    String campus,
    Integer categoryId,
    Integer courseId,
    String specKey,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime deadline,
    long unmetCount
) {
}
