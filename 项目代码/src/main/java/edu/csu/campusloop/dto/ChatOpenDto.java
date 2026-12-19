package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record ChatOpenDto(
    @NotBlank @Size(max = 16) @Pattern(regexp = "item|demand") String contextType,
    @NotNull @Positive Integer contextId
) {
}
