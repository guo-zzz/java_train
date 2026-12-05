package edu.csu.campusloop.dto;

import java.time.LocalDateTime;

public record OperLogDto(Integer operatorId, String operatorRole, String operation, String bizType,
                         Integer bizId, String requestId, Integer elapsedMs, Integer beforeStatus,
                         Integer afterStatus, Integer resultCode, LocalDateTime occurredAt) {
}
