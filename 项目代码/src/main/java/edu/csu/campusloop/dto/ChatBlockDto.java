package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record ChatBlockDto(
    @Positive Integer sessionId,
    @Positive Integer blockedUserId,
    @NotBlank @Size(max = 16) @Pattern(regexp = "(?i)\\s*(block|unblock)\\s*") String action
) {
}
