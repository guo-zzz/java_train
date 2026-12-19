package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.vo.OperLogView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/log")
@RequireRole(Role.ADMIN)
public class LogController {
    private final OperLogService logs;

    public LogController(OperLogService logs) {
        this.logs = logs;
    }

    /** F14：审计查询，仅管理员，只读。 */
    @GetMapping("/list")
    public Result<Page<OperLogView>> list(LogQuery query) {
        return logs.query(query);
    }
}
