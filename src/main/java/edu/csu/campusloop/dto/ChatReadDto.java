package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChatReadDto(
    @NotNull @Positive Integer sessionId,
    @NotNull @Positive Integer lastReadMessageId
) {
}
