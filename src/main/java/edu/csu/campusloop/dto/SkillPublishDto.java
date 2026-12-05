package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SkillPublishDto(
    @NotBlank @Size(max = 60) String name,
    @NotNull Integer skillType,
    @Size(max = 32) String proficiency,
    @Size(max = 500) String description
) {
}
