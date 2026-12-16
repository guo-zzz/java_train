package edu.csu.campusloop.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public record ActivityPublishDto(
    @NotBlank @Size(max = 100) String title,
    @NotBlank @Size(max = 32) String campus,
    @NotBlank @Size(max = 100) String location,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") @NotNull LocalDateTime startAt,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") @NotNull LocalDateTime endAt,
    @NotNull @Positive Integer quota,
    @Size(max = 1000) String description
) {
}
