package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CourseSaveDto(
    @Positive Integer courseId,
    @NotBlank @Size(max = 32) String courseCode,
    @NotBlank @Size(max = 100) String name,
    @Size(max = 100) String major,
    @NotBlank @Size(max = 32) String campus,
    @Size(max = 255) String specHint
) {
}
