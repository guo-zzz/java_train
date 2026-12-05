package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.mapper.StatDailyMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.StatsService;
import edu.csu.campusloop.vo.StatsPoint;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class StatsServiceImpl implements StatsService {
    private final OwnershipGuard ownership;
    private final StatDailyMapper stats;
    private final SysDictMapper dictionary;

    public StatsServiceImpl(OwnershipGuard ownership, StatDailyMapper stats, SysDictMapper dictionary) {
        this.ownership = ownership;
        this.stats = stats;
        this.dictionary = dictionary;
    }

    @Override
    public Result<List<StatsPoint>> trend(StatsQuery query) {
        ownership.requireAdmin();
        BizException.isTrue(query.from() != null && query.to() != null && !query.from().isAfter(query.to()), ResultCode.PARAM_ERROR);
        String campus = query.campus() == null || query.campus().isBlank() ? "ALL" : query.campus();
        BizException.isTrue("ALL".equals(campus) || dictionary.findEnabled("campus", campus) != null, ResultCode.PARAM_ERROR);

        var points = new ArrayList<StatsPoint>();
        for (var row : stats.trend(query.from(), query.to(), campus)) {
            if ("total".equals(row.dimension)) {
                points.add(new StatsPoint(row.statDate, "total", "publish", BigDecimal.valueOf(row.publishCount)));
                points.add(new StatsPoint(row.statDate, "total", "complete", BigDecimal.valueOf(row.completeCount)));
                points.add(new StatsPoint(row.statDate, "total", "donation", BigDecimal.valueOf(row.donationCount)));
                points.add(new StatsPoint(row.statDate, "total", "demand", BigDecimal.valueOf(row.demandCount)));
            } else {
                points.add(new StatsPoint(row.statDate, row.dimension, row.dimensionKey, BigDecimal.valueOf(row.publishCount)));
            }
        }
        return Result.ok(points);
    }
}
