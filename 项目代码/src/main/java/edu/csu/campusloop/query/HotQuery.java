package edu.csu.campusloop.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record HotQuery(
    @NotBlank String campus,
    @Positive Integer categoryId,
    @Min(1) @Max(50) Integer limit
) {
}
