package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;

public record StatsOverview(
    long publishCount,
    long completeCount,
    long donationCount,
    long breachCount,
    long demandCount,
    long respondedCount,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal responseRate,
    Long firstResponseSeconds,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal appointmentCompleteRate,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal verifyRate
) {
}
