package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record ActivitySummary(
    Integer activityId,
    String title,
    String campus,
    String location,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt,
    Integer quota,
    Integer joinedCount,
    Integer status,
    Integer participantCount,
    Integer completeCount
) {
    /**
     * 兼容原有 9 字段调用：有效报名人数在状态同步时与 joinedCount 相同，成交数未知按 0 计。
     * 活动接口统一使用带统计字段的规范构造，由 Service 从 activity_join 与真实流转复核后填充。
     */
    public ActivitySummary(Integer activityId, String title, String campus, String location, LocalDateTime startAt,
                           LocalDateTime endAt, Integer quota, Integer joinedCount, Integer status) {
        this(activityId, title, campus, location, startAt, endAt, quota, joinedCount, status, joinedCount, 0);
    }
}
