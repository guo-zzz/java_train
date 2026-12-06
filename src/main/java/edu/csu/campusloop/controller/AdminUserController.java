package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.UserStatusDto;
import edu.csu.campusloop.dto.VerifyAuditDto;
import edu.csu.campusloop.query.AdminUserQuery;
import edu.csu.campusloop.service.AccountAdminService;
import edu.csu.campusloop.vo.AdminUserView;
import edu.csu.campusloop.vo.UserStatusView;
import edu.csu.campusloop.vo.VerifyStatusView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F12 账号侧处置入口：账号检索、认证复核（API-065）与账号启停（API-066）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/user")
public class AdminUserController {
    private final AccountAdminService accounts;

    public AdminUserController(AccountAdminService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/list")
    public Result<Page<AdminUserView>> list(AdminUserQuery query) {
        return accounts.list(query);
    }

    @PostMapping("/verify")
    public Result<VerifyStatusView> verify(@Valid @RequestBody VerifyAuditDto input) {
        return accounts.auditVerification(input);
    }

    @PostMapping("/status")
    public Result<UserStatusView> status(@Valid @RequestBody UserStatusDto input) {
        return accounts.updateStatus(input);
    }
}
