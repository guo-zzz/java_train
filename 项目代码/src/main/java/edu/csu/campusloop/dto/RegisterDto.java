package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterDto(
    @NotBlank @Size(min = 3, max = 30) String username,
    @NotBlank @Size(min = 6, max = 20) String password,
    @NotBlank @Size(max = 120) @Email String email,
    @NotBlank @Size(max = 32) String studentNo,
    @NotBlank @Size(max = 32) String code,
    @NotBlank @Size(max = 32) String campus
) {
    @Override
    public String toString() {
        return "RegisterDto";
    }
}
