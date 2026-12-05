package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ActivityJoinDto(
    @NotNull @Positive Integer activityId,
    @Positive Integer itemId
) {
}
