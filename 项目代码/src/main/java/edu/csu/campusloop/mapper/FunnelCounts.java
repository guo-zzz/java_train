package edu.csu.campusloop.mapper;

/** 同一订单 cohort 的漏斗阶段计数；confirmed 包含 handover，handover 包含 completed。 */
public record FunnelCounts(
    Long started,
    Long confirmed,
    Long handover,
    Long completed
) {
}
