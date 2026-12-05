package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Size;

public record ProfileUpdateDto(
    @Size(max = 32) String phone,
    @Size(max = 255) String avatarPath,
    @Size(max = 32) String campus
) {
}
