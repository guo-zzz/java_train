package edu.csu.campusloop.query;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record StatsQuery(
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
    String campus
) {
}
