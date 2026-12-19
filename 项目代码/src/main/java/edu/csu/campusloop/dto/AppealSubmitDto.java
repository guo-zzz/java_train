package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AppealSubmitDto(
    @NotNull @Positive Integer creditLogId,
    @NotBlank @Size(max = 500) String reason
) {
}
