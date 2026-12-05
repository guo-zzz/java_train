package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OrderVerifyDto(
    @NotNull @Positive Integer orderId,
    @NotBlank @Size(max = 255) String verifyCode
) {
    @Override
    public String toString() {
        return "OrderVerifyDto";
    }
}
