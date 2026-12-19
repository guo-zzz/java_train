package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record DictUpdateDto(
    @NotBlank @Size(max = 64) String dictCode,
    @Size(max = 100) String label,
    JsonNode valueJson,
    @Min(0) @Max(1) Integer status,
    Integer sortNo
) {
}
