package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DepartureIdDto(@NotNull @Positive Integer listId) {
}
