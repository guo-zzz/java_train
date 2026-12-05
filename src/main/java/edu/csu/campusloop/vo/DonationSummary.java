package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record DonationSummary(
    Integer donationId,
    Integer itemId,
    String itemTitle,
    Integer clubId,
    String clubName,
    Integer status,
    Integer certificateStatus,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime receivedAt
) {
}
