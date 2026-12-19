package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendCodeDto(
    @NotBlank @Size(max = 120) @Email String email
) {
}
