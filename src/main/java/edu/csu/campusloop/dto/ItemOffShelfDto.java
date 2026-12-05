package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ItemOffShelfDto(
    @NotNull @Positive Integer itemId,
    @Size(max = 255) String reason
) {
}
