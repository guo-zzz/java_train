package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.UserStatusDto;
import edu.csu.campusloop.dto.VerifyAuditDto;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.AccountAdminService;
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

    public AccountAdminServiceImpl(UserMapper users, OperLogService logs) {
        this.users = users;
        this.logs = logs;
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

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
