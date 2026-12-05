package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AppealAuditDto(
    @NotNull @Positive Integer appealId,
    @NotNull Boolean pass,
    @Size(max = 500) String result
) {
}
