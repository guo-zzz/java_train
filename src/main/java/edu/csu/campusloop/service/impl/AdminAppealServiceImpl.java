package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.entity.*;
import edu.csu.campusloop.mapper.*;
import edu.csu.campusloop.service.*;
import edu.csu.campusloop.util.*;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static edu.csu.campusloop.common.BizException.isTrue;
import static edu.csu.campusloop.common.ResultCode.*;

@Service
public class AdminAppealServiceImpl implements AdminAppealService {
    private final OwnershipGuard guard;
    private final CreditAppealMapper appeals;
    private final CreditLogMapper logs;
    private final CreditService credit;
    private final TradeSupport support;
    private final UserMapper users;

    public AdminAppealServiceImpl(OwnershipGuard guard,
            CreditAppealMapper appeals,
            CreditLogMapper logs,
            CreditService credit,
            TradeSupport support,
            UserMapper users) {
        this.guard = guard;
        this.appeals = appeals;
        this.logs = logs;
        this.credit = credit;
        this.support = support;
        this.users = users;
    }

    @Override
    @Idempotent(api = "API-078", readCommitted = true)
    @AuditLog(operation = "appeal.audit", bizType = "appeal")
    @Transactional(rollbackFor = Exception.class)
    public Result<AppealView> audit(AppealAuditDto q) {
        guard.requireAdmin();
        var a = appeals.findForUpdate(q.appealId());
        isTrue(a != null, NOT_FOUND);
        isTrue(a.status == Statuses.Appeal.PENDING.code(), INVALID_STATE);
        a.reviewerId = UserContext.require().userId();
        a.result = q.result();
        a.status = (q.pass() ? Statuses.Appeal.UPHELD : Statuses.Appeal.REJECTED).code();
        if (q.pass()) {
            users.findPublisherForUpdate(a.userId);
            var log = logs.findById(a.creditLogId);
            isTrue(log != null && log.userId.equals(a.userId) && !"appeal".equals(log.bizType), INVALID_STATE);
            String key = "appeal:" + a.id + ":reverse";
            credit.apply(new CreditEvent(key, a.userId, "reversal", -log.delta, "appeal", a.id, "申诉成立，冲正原流水 #" + log.id));
            a.reversalLogId = logs.findByEventKey(key).id;
        }
        isTrue(appeals.decide(a) == 1, INVALID_STATE);
        support.notice("appeal", a.id, a.userId, "result", q.pass() ? "申诉成立，已冲正" : "申诉未通过");
        AuditContext.change(a.id, Statuses.Appeal.PENDING.code(), a.status, null);
        return Result.ok(CreditHistoryServiceImpl.appealView(a));
    }


}
