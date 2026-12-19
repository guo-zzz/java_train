package edu.csu.campusloop.mapper;

/** stat_daily 区间汇总的内部行；字段均为非负计数，缺失行为 0。 */
public record StatsOverviewRow(
    Long publishCount,
    Long completeCount,
    Long donationCount,
    Long breachCount,
    Long demandCount,
    Long respondedCount,
    Long responseSecondsSum,
    Long appointmentCount,
    Long appointmentCompleteCount
) {
}
