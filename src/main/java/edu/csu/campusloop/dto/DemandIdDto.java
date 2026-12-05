package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DemandIdDto(@NotNull @Positive Integer demandId) {
}
