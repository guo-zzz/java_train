package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MarketPriceView(
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal mean,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal min,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal max,
    Integer sampleSize,
    boolean insufficient,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt
) {
}
