package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SwapConfirmDto(
    @NotNull @Positive Integer groupId,
    @NotNull @Positive Integer giveItemId,
    @NotNull @Positive Integer receiveItemId
) {
}
