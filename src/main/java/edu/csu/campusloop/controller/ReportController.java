package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ReportSubmitDto;
import edu.csu.campusloop.service.ReportService;
import edu.csu.campusloop.vo.ReportSummary;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F12 用户侧举报入口：API-079。 */
@RestController
@RequestMapping("/api/report")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping("/submit")
    public Result<ReportSummary> submit(@Valid @RequestBody ReportSubmitDto input) {
        return reports.submit(input);
    }
}
