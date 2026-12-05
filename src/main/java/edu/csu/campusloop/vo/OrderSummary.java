package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record OrderSummary(
    Integer orderId,
    String orderNo,
    String tradeMode,
    Integer orderStatus,
    String itemTitle,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appointmentAt,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
