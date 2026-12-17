package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.AppealAuditDto;
import edu.csu.campusloop.service.AdminAppealService;
import edu.csu.campusloop.vo.AppealView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-078 积分申诉复核（后台入口，接口骨架）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/credit/appeal")
public class AdminAppealController {
    private final AdminAppealService appeals;

    public AdminAppealController(AdminAppealService appeals) {
        this.appeals = appeals;
    }

    @PostMapping("/audit")
    public Result<AppealView> audit(@Valid @RequestBody AppealAuditDto input) {
        return appeals.audit(input);
    }
}
