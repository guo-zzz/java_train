package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DictDisableDto(
    @NotBlank @Size(max = 64) String dictCode
) {
}
