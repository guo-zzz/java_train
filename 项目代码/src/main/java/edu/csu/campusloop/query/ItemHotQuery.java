package edu.csu.campusloop.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ItemHotQuery(
    @NotBlank String campus,
    @Min(1) @Max(50) Integer limit
) {
}
