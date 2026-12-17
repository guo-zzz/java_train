package edu.csu.campusloop.query;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record SwapCandidateQuery(@NotBlank String campus, @Positive Integer itemId) {
}
