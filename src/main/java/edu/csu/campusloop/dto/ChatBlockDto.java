package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ChatBlockDto(
    @Positive Integer sessionId,
    @Positive Integer blockedUserId,
    @NotBlank @Size(max = 16) String action
) {
}
