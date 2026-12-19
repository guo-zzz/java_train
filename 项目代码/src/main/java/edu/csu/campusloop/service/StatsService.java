package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.vo.FunnelPoint;
import edu.csu.campusloop.vo.StatsOverview;
import edu.csu.campusloop.vo.StatsPoint;
import java.util.List;

public interface StatsService {
    Result<StatsOverview> overview(StatsQuery query);

    Result<List<StatsPoint>> trend(StatsQuery query);

    Result<List<FunnelPoint>> funnel(StatsQuery query);
}
