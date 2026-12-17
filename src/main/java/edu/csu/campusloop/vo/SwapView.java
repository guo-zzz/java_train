package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

public record SwapView(
    Integer groupId,
    String groupNo,
    Integer status,
    Integer confirmedCount,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appointmentAt,
    String tradePlace,
    List<ConfirmFlag> confirmFlags,
    List<ConfirmFlag> appointmentFlags,
    List<ConfirmFlag> arrivalFlags,
    List<ConfirmFlag> verificationFlags,
    String cancelReason
) {
}
