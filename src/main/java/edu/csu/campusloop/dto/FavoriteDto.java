package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record FavoriteDto(
    @NotNull @Positive Integer itemId,
    @NotNull Boolean favorite
) {
}
