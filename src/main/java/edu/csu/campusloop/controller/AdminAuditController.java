package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.ItemAuditDto;
import edu.csu.campusloop.query.AuditQuery;
import edu.csu.campusloop.service.ContentAuditService;
import edu.csu.campusloop.vo.BatchFailure;
import edu.csu.campusloop.vo.ItemAuditView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/item")
public class AdminAuditController {
    private final ContentAuditService audits;

    public AdminAuditController(ContentAuditService audits) {
        this.audits = audits;
    }

    @GetMapping("/pending")
    public Result<Page<ItemAuditView>> pending(AuditQuery query) {
        return audits.itemPending(query);
    }

    @PostMapping("/audit")
    public Result<List<BatchFailure>> audit(@Valid @RequestBody ItemAuditDto input) {
        return audits.itemAudit(input);
    }
}
