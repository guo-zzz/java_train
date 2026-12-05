package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReportSubmitDto(
    @NotBlank @Size(max = 24) String targetType,
    @NotNull @Positive Integer targetId,
    @NotBlank @Size(max = 500) String reason,
    List<@Positive Integer> evidenceIds
) {
}
