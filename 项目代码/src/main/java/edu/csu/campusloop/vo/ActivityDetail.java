package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

public record ActivityDetail(
    Integer activityId,
    String title,
    String campus,
    String location,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt,
    Integer quota,
    Integer joinedCount,
    Integer status,
    List<ItemSummary> items,
    Integer myJoinStatus,
    String description
) {
}
