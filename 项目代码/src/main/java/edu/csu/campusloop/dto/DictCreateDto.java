package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

public record DictCreateDto(
    @NotBlank @Size(max = 64) String dictCode,
    @NotBlank @Size(max = 100) String label,
    JsonNode valueJson,
    Integer sortNo
) {
}
