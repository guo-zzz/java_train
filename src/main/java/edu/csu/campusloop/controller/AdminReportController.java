package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.ReportClaimDto;
import edu.csu.campusloop.dto.ReportHandleDto;
import edu.csu.campusloop.query.EvidenceQuery;
import edu.csu.campusloop.query.ReportListQuery;
import edu.csu.campusloop.service.ReportService;
import edu.csu.campusloop.vo.EvidenceView;
import edu.csu.campusloop.vo.ReportSummary;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F12 举报管理入口：列表（API-046）、认领（API-119）、证据授权（API-080）、处置（API-047）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/report")
public class AdminReportController {
    private final ReportService reports;

    public AdminReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/list")
    public Result<Page<ReportSummary>> list(ReportListQuery query) {
        return reports.list(query);
    }

    @PostMapping("/claim")
    public Result<ReportSummary> claim(@Valid @RequestBody ReportClaimDto input) {
        return reports.claim(input);
    }

    @PostMapping("/handle")
    public Result<ReportSummary> handle(@Valid @RequestBody ReportHandleDto input) {
        return reports.handle(input);
    }

    @GetMapping("/evidence")
    public Result<List<EvidenceView>> evidence(@RequestParam Integer reportId,
                                               @RequestParam(required = false) Integer sessionId) {
        return reports.evidence(new EvidenceQuery(reportId, sessionId));
    }
}
