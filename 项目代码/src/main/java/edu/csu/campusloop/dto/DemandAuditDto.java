package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DemandAuditDto(
    @NotNull @Positive Integer demandId,
    @NotNull Boolean pass,
    @Size(max = 255) String remark
) {
}
