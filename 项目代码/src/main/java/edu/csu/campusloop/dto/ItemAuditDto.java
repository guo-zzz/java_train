package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ItemAuditDto(
    @NotEmpty @Size(max = 100) List<@Positive Integer> ids,
    @NotNull Boolean pass,
    @Size(max = 255) String remark
) {
}
