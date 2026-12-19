package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TemplateSaveDto(
    @Positive Integer templateId,
    @NotBlank @Size(max = 100) String name,
    @NotNull @Positive Integer categoryId,
    @Positive Integer courseId,
    @NotBlank @Size(max = 80) String title,
    @NotBlank @Size(max = 120) String specKey,
    @Size(max = 255) String accessoryHint,
    @Min(0) @Max(1) Integer status
) {
}
