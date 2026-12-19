package edu.csu.campusloop.mapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 近 180 天有效寄售成交样本的聚合行；无样本时 sampleSize=0，其余为 null。 */
public record MarketPriceAggregate(
    Integer sampleSize,
    BigDecimal mean,
    BigDecimal min,
    BigDecimal max,
    LocalDateTime startAt,
    LocalDateTime endAt
) {
}
