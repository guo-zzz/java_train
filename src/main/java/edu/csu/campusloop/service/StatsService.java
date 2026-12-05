package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.vo.StatsPoint;
import java.util.List;

public interface StatsService {
    Result<List<StatsPoint>> trend(StatsQuery query);
}
