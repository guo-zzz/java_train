package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitVerifyDto(
    @NotBlank @Size(max = 50) String realName,
    @NotBlank @Size(max = 32) String studentNo,
    @NotBlank @Size(max = 255) String reason
) {
    @Override
    public String toString() {
        return "SubmitVerifyDto";
    }
}
