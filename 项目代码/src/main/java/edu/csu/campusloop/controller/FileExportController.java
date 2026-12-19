package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.query.LedgerQuery;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.query.StatsQuery;
import edu.csu.campusloop.service.FileExportService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FileExportController {
    private final FileExportService exports;

    public FileExportController(FileExportService exports) {
        this.exports = exports;
    }

    @RequireRole(Role.ADMIN)
    @GetMapping("/api/admin/stats/export")
    public ResponseEntity<Resource> stats(StatsQuery query) {
        return exports.stats(query).response();
    }

    @RequireRole(Role.ADMIN)
    @GetMapping("/api/admin/log/export")
    public ResponseEntity<Resource> logs(LogQuery query) {
        return exports.logs(query).response();
    }

    @RequireRole({Role.ADMIN, Role.CLUB})
    @GetMapping("/api/donation/ledger/export")
    public ResponseEntity<Resource> ledger(@Valid LedgerQuery query) {
        return exports.ledger(query).response();
    }
}
