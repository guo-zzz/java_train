package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ChatSendDto(
    @NotNull @Positive Integer sessionId,
    @NotBlank @Size(max = 1000) String content,
    @NotBlank @Size(max = 64) String clientMessageId
) {
}
