package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SkillIdDto(
    @NotNull @Positive Integer skillId
) {
}
