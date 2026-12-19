package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record MatchView(
    Integer matchId,
    Integer demandId,
    Integer itemId,
    String itemTitle,
    Integer source,
    Integer status,
    String reason,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
    String demandTitle,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime demandDeadline,
    Integer demandStatus,
    String requesterAlias,
    String supplierAlias
) {
}
