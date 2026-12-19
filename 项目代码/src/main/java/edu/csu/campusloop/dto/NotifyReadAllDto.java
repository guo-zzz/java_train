package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Size;

public record NotifyReadAllDto(
    @Size(max = 24) String notifyType
) {
}
