package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReviewSubmitDto(
    @Positive Integer orderId,
    @Positive Integer swapGroupId,
    @NotNull @Min(1) @Max(5) Integer rating,
    List<String> tags,
    @Size(max = 500) String content
) {
}
