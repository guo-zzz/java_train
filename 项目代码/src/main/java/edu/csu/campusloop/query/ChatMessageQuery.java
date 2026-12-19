package edu.csu.campusloop.query;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChatMessageQuery(
    @NotNull @Positive Integer sessionId,
    @Positive Integer afterMessageId,
    Integer pageSize
) {
}
