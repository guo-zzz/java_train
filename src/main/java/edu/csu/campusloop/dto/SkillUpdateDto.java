package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SkillUpdateDto(
    @NotNull @Positive Integer skillId,
    @Size(max = 60) String name,
    @Size(max = 32) String proficiency,
    @Size(max = 500) String description
) {
}
