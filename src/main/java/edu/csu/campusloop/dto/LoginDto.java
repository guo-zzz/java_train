package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginDto(
    @NotBlank @Size(min = 3, max = 30) String username,
    @NotBlank @Size(min = 6, max = 20) String password,
    @Size(max = 16) String role
) {
    @Override
    public String toString() {
        return "LoginDto";
    }
}
