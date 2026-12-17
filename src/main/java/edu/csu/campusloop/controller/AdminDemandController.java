package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.service.AdminDemandService;
import edu.csu.campusloop.vo.DemandAuditView;
import edu.csu.campusloop.vo.DemandView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-093 待审求物与 API-094 求物内容审核（后台入口，接口骨架）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/demand")
public class AdminDemandController {
    private final AdminDemandService demands;

    public AdminDemandController(AdminDemandService demands) {
        this.demands = demands;
    }

    @GetMapping("/pending")
    public Result<Page<DemandAuditView>> pending(PageQuery query) {
        return demands.pending(query);
    }

    @PostMapping("/audit")
    public Result<DemandView> audit(@Valid @RequestBody DemandAuditDto input) {
        return demands.audit(input);
    }
}
