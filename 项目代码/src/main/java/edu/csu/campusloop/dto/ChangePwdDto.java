package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePwdDto(
    @NotBlank @Size(min = 6, max = 20) String oldPassword,
    @NotBlank @Size(min = 6, max = 20) String newPassword
) {
    @Override
    public String toString() {
        return "ChangePwdDto";
    }
}
