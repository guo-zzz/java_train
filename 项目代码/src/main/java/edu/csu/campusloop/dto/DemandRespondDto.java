package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DemandRespondDto(
    @NotNull @Positive Integer demandId,
    @NotNull @Positive Integer itemId,
    @Size(max = 255) String note
) {
}
