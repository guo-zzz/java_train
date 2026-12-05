package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ClubSaveDto(
    @Positive Integer clubId,
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(max = 32) String campus,
    @NotBlank @Size(max = 500) String acceptScope,
    @Size(max = 255) String contactHint,
    @Min(0) @Max(1) Integer status
) {
}
