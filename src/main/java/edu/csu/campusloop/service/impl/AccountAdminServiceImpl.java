package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.UserStatusDto;
import edu.csu.campusloop.dto.VerifyAuditDto;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.entity.User;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.AdminUserQuery;
import edu.csu.campusloop.service.AccountAdminService;
import edu.csu.campusloop.vo.AdminUserView;
import edu.csu.campusloop.vo.UserStatusView;
import edu.csu.campusloop.vo.VerifyStatusView;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AccountAdminServiceImpl implements AccountAdminService {
    private final UserMapper users;
    private final OperLogService logs;
    private final OwnershipGuard ownership;

    public AccountAdminServiceImpl(UserMapper users, OperLogService logs, OwnershipGuard ownership) {
        this.users = users;
        this.logs = logs;
        this.ownership = ownership;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<AdminUserView>> list(AdminUserQuery query) {
        ownership.requireAdmin();
        Integer verifyStatus = query.getVerifyStatus();
        Integer status = query.getStatus();
        // 码值与 Statuses.Verify、Statuses.User 一致，页面传越界值时直接 1001，不落到 SQL。
        BizException.isTrue(verifyStatus == null || (verifyStatus >= 0 && verifyStatus <= 4),
                ResultCode.PARAM_ERROR);
        BizException.isTrue(status == null || (status >= 0 && status <= 1), ResultCode.PARAM_ERROR);
        String keyword = query.getKeyword() == null ? "" : query.getKeyword().strip();
        BizException.isTrue(keyword.length() <= 32, ResultCode.PARAM_ERROR);
        int offset = (int) PageUtils.offset(query);
        int limit = PageUtils.pageSize(query);
        return Result.ok(PageUtils.load(users.countAdminPage(verifyStatus, status, keyword), query,
                () -> users.findAdminPage(verifyStatus, status, keyword, offset, limit).stream()
                        .map(AccountAdminServiceImpl::view).toList()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<VerifyStatusView> auditVerification(VerifyAuditDto input) {
        int pending = Statuses.Verify.PENDING_REVIEW.code();
        var target = users.findById(input.userId());
        BizException.isTrue(target != null, ResultCode.NOT_FOUND);
        // 只有待复核的账号可被复核；已通过或已驳回再次提交一律 2005。
        BizException.isTrue(target.verifyStatus != null && target.verifyStatus == pending,
                ResultCode.INVALID_STATE);
        String remark = input.remark() == null ? "" : input.remark().strip();
        // 驳回必须写明原因，仅空白等同未填；通过时忽略 remark。
        BizException.isTrue(input.pass() || !remark.isEmpty(), ResultCode.PARAM_ERROR);
        int next = input.pass() ? Statuses.Verify.APPROVED.code() : Statuses.Verify.REJECTED.code();
        // 条件更新带 verify_status = 待复核，并发重复复核只有一次能成功。
        BizException.isTrue(users.auditVerification(target.id, pending, next) == 1,
                ResultCode.INVALID_STATE);
        write("user.verify.audit", target.id, pending, next, input.pass() ? null : "remark=" + remark);
        return Result.ok(new VerifyStatusView(next));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<UserStatusView> updateStatus(UserStatusDto input) {
        var actor = UserContext.require();
        int disabled = Statuses.User.DISABLED.code();
        // 禁止停用自己：保留账号状态与当前会话，否则管理员会把自己锁在系统外。
        BizException.isTrue(!(input.userId().equals(actor.userId()) && input.status() == disabled),
                ResultCode.INVALID_STATE);
        var target = users.findById(input.userId());
        BizException.isTrue(target != null, ResultCode.NOT_FOUND);
        BizException.isTrue(users.updateStatus(target.id, input.status()) == 1, ResultCode.NOT_FOUND);
        // 停用后不需要手动踢会话：AuthInterceptor 每次请求比对 status，不满足即 logout 并返回 1005。
        write("user.status", target.id, target.status, input.status(), "reason=" + input.reason().strip());
        return Result.ok(new UserStatusView(target.id, input.status()));
    }

    private void write(String operation, Integer targetId, Integer before, Integer after, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "user";
        log.bizId = targetId;
        String summary = "before=" + before + ", after=" + after;
        if (detail != null && !detail.isBlank()) {
            summary = summary + ", " + detail;
        }
        log.summary = clamp(summary, 1000);
        log.resultCode = ResultCode.SUCCESS.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank()
                ? UUID.randomUUID().toString() : clamp(requestId, 64);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static AdminUserView view(User row) {
        return new AdminUserView(row.id, row.username, row.publicAlias, row.realName, row.studentNo,
                maskEmail(row.email), maskPhone(row.phone), row.campus, row.creditScore, row.verifyStatus,
                row.status, row.createdAt);
    }

    /** 邮箱保留首字符与域名，其余打码；未填写时返回 null。 */
    private static String maskEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        int at = value.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return value.charAt(0) + "***" + value.substring(at);
    }

    /** 手机号保留前三位与后四位；不足八位时整体打码。 */
    private static String maskPhone(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String digits = value.strip();
        if (digits.length() < 8) {
            return "****";
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
