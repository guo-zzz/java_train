package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DonationApplyDto(
    @NotNull @Positive Integer itemId,
    @NotNull @Positive Integer clubId
) {
}
