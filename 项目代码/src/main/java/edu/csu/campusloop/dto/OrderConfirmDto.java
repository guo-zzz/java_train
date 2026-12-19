package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record OrderConfirmDto(
    @NotNull @Positive Integer orderId,
    BigDecimal agreedPrice
) {
}
