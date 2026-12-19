package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SkillInviteDto(
    @NotNull @Positive Integer targetSkillId,
    @Positive Integer toUserId,
    @NotNull @Positive Integer offerSkillId,
    @Size(max = 200) String message
) {
}
