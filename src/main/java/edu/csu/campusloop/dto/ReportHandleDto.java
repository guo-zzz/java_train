package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReportHandleDto(
    @NotNull @Positive Integer reportId,
    @NotBlank @Size(max = 32) String action,
    @Size(max = 500) String remark
) {
}
