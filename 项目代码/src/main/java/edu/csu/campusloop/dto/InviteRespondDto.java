package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record InviteRespondDto(
    @NotNull @Positive Integer invitationId,
    @NotBlank @Size(max = 16) String action
) {
}
