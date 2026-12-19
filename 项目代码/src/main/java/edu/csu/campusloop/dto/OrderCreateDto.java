package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OrderCreateDto(
    @NotNull @Positive Integer itemId,
    @NotBlank @Size(max = 16) String tradeMode,
    @Positive Integer offerItemId,
    @Size(max = 200) String message,
    @Positive Integer demandId
) {
}
