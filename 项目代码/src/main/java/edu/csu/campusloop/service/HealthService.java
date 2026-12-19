package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.vo.HealthView;

public interface HealthService {
    Result<HealthView> health();
}
