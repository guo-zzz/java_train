package edu.csu.campusloop.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** F11 统计看板的专用只读查询；日表聚合写入仍由 StatDailyMapper 负责。 */
@Mapper
public interface StatisticsQueryMapper {
    /** 汇总指定校区、指定日期闭区间内 dimension=total / dimension_key=ALL 的 stat_daily 行。 */
    StatsOverviewRow overview(@Param("from") LocalDate from, @Param("to") LocalDate to,
                              @Param("campus") String campus);

    /** 按 [start, end) 创建的普通流转单 cohort 统计四个转化阶段；campus 为 ALL 时不作校区限制。 */
    FunnelCounts funnel(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                        @Param("campus") String campus);
}
