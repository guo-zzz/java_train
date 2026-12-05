package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SwapVerifyDto(
    @NotNull @Positive Integer groupId,
    @NotBlank @Size(max = 255) String verifyCode
) {
    @Override
    public String toString() {
        return "SwapVerifyDto";
    }
}
