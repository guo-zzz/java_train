package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderDetail(Integer orderId, String orderNo, String tradeMode,
                          @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal agreedPrice, Integer orderStatus,
                          ItemSummary item, ItemSummary offerItem,
                          @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appointmentAt,
                          String tradePlace, List<String> participantAliases, List<ConfirmFlag> confirmFlags,
                          String message, String closeReason) {
}
