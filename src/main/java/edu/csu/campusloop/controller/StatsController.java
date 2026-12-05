package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.StatsService;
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

    @GetMapping("/api/admin/stats/trend")
    public Result<List<StatsPoint>> trend(StatsQuery query) {
        return stats.trend(query);
    }
}
