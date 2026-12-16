package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.StatsService;
import edu.csu.campusloop.vo.FunnelPoint;
import edu.csu.campusloop.vo.StatsOverview;
import edu.csu.campusloop.vo.StatsPoint;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequireRole(Role.ADMIN)
public class StatsController {
    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/api/admin/stats/overview")
    public Result<StatsOverview> overview(StatsQuery query) {
        return stats.overview(query);
    }

    @GetMapping("/api/admin/stats/trend")
    public Result<List<StatsPoint>> trend(StatsQuery query) {
        return stats.trend(query);
    }

    @GetMapping("/api/admin/stats/funnel")
    public Result<List<FunnelPoint>> funnel(StatsQuery query) {
        return stats.funnel(query);
    }
}
