package edu.csu.campusloop.dto;

import jakarta.validation.constraints.*;

public record BreachDto(@Positive @NotNull Integer orderId,
                        @NotNull @Pattern(regexp = "from|to") String party,
                        @NotBlank @Size(max = 180) String evidence) {
}
