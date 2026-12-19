package edu.csu.campusloop.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record ActivitySaveDto(@Positive Integer activityId, @Size(max = 100) String title,
                              @Size(max = 32) String campus, @Size(max = 100) String location,
                              @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
                              @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt,
                              @Positive Integer quota) {
}
