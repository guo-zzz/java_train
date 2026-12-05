package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;

public record StatsPoint(
    LocalDate date,
    String dimension,
    String dimensionKey,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal value
) {
}
