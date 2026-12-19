package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DonationAuditDto(
    @NotNull @Positive Integer donationId,
    @NotNull Boolean pass,
    @Size(max = 255) String remark
) {
}
