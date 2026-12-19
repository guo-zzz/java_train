package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.mapper.StatisticsQueryMapper;
import edu.csu.campusloop.mapper.StatDailyMapper;
import edu.csu.campusloop.mapper.FunnelCounts;
import edu.csu.campusloop.mapper.StatsOverviewRow;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.StatsService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.FunnelPoint;
import edu.csu.campusloop.vo.StatsOverview;
import edu.csu.campusloop.vo.StatsPoint;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class StatsServiceImpl implements StatsService {
    /** 区间计数指标保留 4 位小数，四舍五入；分母为 0 时由调用方返回 null。 */
    private static final int RATE_SCALE = 4;

    private final OwnershipGuard ownership;
    private final StatDailyMapper stats;
    private final SysDictMapper dictionary;
    private final StatisticsQueryMapper statistics;

    public StatsServiceImpl(OwnershipGuard ownership, StatDailyMapper stats, SysDictMapper dictionary,
                            StatisticsQueryMapper statistics) {
        this.ownership = ownership;
        this.stats = stats;
        this.dictionary = dictionary;
        this.statistics = statistics;
    }

    /**
     * F11 总览：只汇总 stat_daily 中 dimension=total、dimension_key=ALL 的行。
     * 具体校区只看该校区行，ALL 只看校园总计行，二者不会重复相加。
     * from/to 同时为空时默认最近 30 个自然日（含今天）；只传一端或 from &gt; to 返回 1001。
     */
    @Override
    public Result<StatsOverview> overview(StatsQuery query) {
        ownership.requireAdmin();
        LocalDate from = query == null ? null : query.from();
        LocalDate to = query == null ? null : query.to();
        if (from == null && to == null) {
            to = TimeUtil.now().toLocalDate();
            from = to.minusDays(29);
        } else {
            BizException.isTrue(from != null && to != null && !from.isAfter(to), ResultCode.PARAM_ERROR);
        }
        String campus = campus(query == null ? null : query.campus());

        StatsOverviewRow sums = statistics.overview(from, to, campus);
        long publishCount = number(sums == null ? null : sums.publishCount());
        long completeCount = number(sums == null ? null : sums.completeCount());
        long donationCount = number(sums == null ? null : sums.donationCount());
        long breachCount = number(sums == null ? null : sums.breachCount());
        long demandCount = number(sums == null ? null : sums.demandCount());
        long respondedCount = number(sums == null ? null : sums.respondedCount());
        long responseSecondsSum = number(sums == null ? null : sums.responseSecondsSum());
        long appointmentCount = number(sums == null ? null : sums.appointmentCount());
        long appointmentCompleteCount = number(sums == null ? null : sums.appointmentCompleteCount());

        // 计数为 0 时所有比率与首次响应均值保留 null，不用 0 或伪造值代替“暂无数据”。
        Long firstResponseSeconds = averageSeconds(responseSecondsSum, respondedCount);
        // 核销率 = 已完成流转数 / (已完成流转数 + 确认违约数)：应履约订单最终核销完成的比例。
        BigDecimal verifyRate = ratio(completeCount, completeCount + breachCount);
        return Result.ok(new StatsOverview(publishCount, completeCount, donationCount, breachCount,
                demandCount, respondedCount, ratio(respondedCount, demandCount), firstResponseSeconds,
                ratio(appointmentCompleteCount, appointmentCount), verifyRate));
    }

    @Override
    public Result<List<StatsPoint>> trend(StatsQuery query) {
        ownership.requireAdmin();
        BizException.isTrue(query != null && query.from() != null && query.to() != null
                && !query.from().isAfter(query.to()), ResultCode.PARAM_ERROR);
        String campus = campus(query.campus());

        var points = new ArrayList<StatsPoint>();
        for (var row : stats.trend(query.from(), query.to(), campus)) {
            if ("total".equals(row.dimension)) {
                points.add(new StatsPoint(row.statDate, "total", "publish", BigDecimal.valueOf(row.publishCount)));
                points.add(new StatsPoint(row.statDate, "total", "complete", BigDecimal.valueOf(row.completeCount)));
                points.add(new StatsPoint(row.statDate, "total", "donation", BigDecimal.valueOf(row.donationCount)));
                points.add(new StatsPoint(row.statDate, "total", "breach", BigDecimal.valueOf(row.breachCount)));
                points.add(new StatsPoint(row.statDate, "total", "demand", BigDecimal.valueOf(row.demandCount)));
            } else {
                points.add(new StatsPoint(row.statDate, row.dimension, row.dimensionKey, BigDecimal.valueOf(row.publishCount)));
            }
        }
        return Result.ok(points);
    }

    /**
     * F11 转化漏斗：以统计区间内创建的普通流转单（exchange_order，含 exchange/consign）为同一 cohort。
     * 不混入三人换物组、求物、捐赠；按 campus 过滤时使用目标物品 i.campus。
     * 四个阶段条件逐级包含（后一阶段条件 = 前一阶段条件 AND 新证据），保证计数单调不增。
     * 1 发起流转：区间内创建且未删除的普通流转单。
     * 2 确认接单：当前状态为已确认/待面交/完成，或存在只有接单后才写入的预约、核销、完成证据；
     *   仅 order_status=4（取消）不足以证明确认过，单独不计入。
     * 3 进入面交：已保存预约时间且双方均确认预约（appointment_from_ok=appointment_to_ok=1）。
     * 4 完成核销：在已进入面交的基础上当前 order_status=3；不限制完成时间，仍归属创建区间所在 cohort。
     */
    @Override
    public Result<List<FunnelPoint>> funnel(StatsQuery query) {
        ownership.requireAdmin();
        BizException.isTrue(query != null && query.from() != null && query.to() != null
                && !query.from().isAfter(query.to()), ResultCode.PARAM_ERROR);
        String campus = campus(query.campus());
        LocalDateTime start = query.from().atStartOfDay();
        LocalDateTime end = query.to().plusDays(1).atStartOfDay();

        FunnelCounts counts = statistics.funnel(start, end, campus);
        List<FunnelPoint> points = List.of(
                new FunnelPoint("发起流转", number(counts == null ? null : counts.started())),
                new FunnelPoint("确认接单", number(counts == null ? null : counts.confirmed())),
                new FunnelPoint("进入面交", number(counts == null ? null : counts.handover())),
                new FunnelPoint("完成核销", number(counts == null ? null : counts.completed())));
        return Result.ok(points);
    }

    private String campus(String requested) {
        String campus = requested == null || requested.isBlank() ? "ALL" : requested;
        BizException.isTrue("ALL".equals(campus) || dictionary.findEnabled("campus", campus) != null,
                ResultCode.PARAM_ERROR);
        return campus;
    }

    private static long number(Long value) {
        return value == null ? 0L : value;
    }

    private static BigDecimal ratio(long numerator, long denominator) {
        if (denominator == 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 首次有效响应平均秒数：区间 response_seconds_sum / responded_count，整数向下取整；无有效响应为 null。 */
    private static Long averageSeconds(long secondsSum, long respondedCount) {
        if (respondedCount == 0) {
            return null;
        }
        return secondsSum / respondedCount;
    }
}
