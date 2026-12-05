package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.service.HealthService;
import edu.csu.campusloop.vo.HealthView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/api/health")
    public Result<HealthView> health() {
        return healthService.health();
    }
}
