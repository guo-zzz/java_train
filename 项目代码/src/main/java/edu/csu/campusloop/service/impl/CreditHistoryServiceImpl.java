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
public class CreditHistoryServiceImpl implements CreditHistoryService {
    private final OwnershipGuard guard;
    private final ProfileService profile;
    private final UserMapper users;
    private final CreditLogMapper logs;
    private final CreditAppealMapper appeals;
    private final TradeSupport support;

    public CreditHistoryServiceImpl(OwnershipGuard guard,
            ProfileService profile,
            UserMapper users,
            CreditLogMapper logs,
            CreditAppealMapper appeals,
            TradeSupport support) {
        this.guard = guard;
        this.profile = profile;
        this.users = users;
        this.logs = logs;
        this.appeals = appeals;
        this.support = support;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<CreditLogView>> log(PageQuery q) {
        return profile.credit(q);
    }

    @Override
    @Idempotent(api = "API-027", readCommitted = true)
    @AuditLog(operation = "credit.appeal", bizType = "credit")
    @Transactional(rollbackFor = Exception.class)
    public Result<AppealView> appeal(AppealSubmitDto q) {
        int uid = UserContext.require().userId();
        users.findPublisherForUpdate(uid);
        var log = logs.findById(q.creditLogId());
        isTrue(log != null, NOT_FOUND);
        guard.requireOwner(log.userId, "credit");
        isTrue(!"appeal".equals(log.bizType), INVALID_STATE);
        isTrue(!appeals.submitted(log.id), DUPLICATE_APPEAL);
        var a = new CreditAppeal();
        a.userId = uid;
        a.creditLogId = log.id;
        a.reason = q.reason();
        a.status = Statuses.Appeal.PENDING.code();
        appeals.insert(a);
        for (int admin : users.activeAdmins()) support.notice("appeal", a.id, admin, "new", "有新的积分申诉");
        AuditContext.change(a.id, null, a.status, null);
        return Result.ok(appealView(appeals.findById(a.id)));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<AppealView>> appeals(AppealListQuery q) {
        var u = UserContext.require();
        Integer id = u.role() == Role.ADMIN ? null : u.userId();
        var status = q.getStatus();
        isTrue(status == null || status >= 0 && status <= 2, PARAM_ERROR);
        return Result.ok(PageUtils.load(appeals.total(id, status), q, () -> appeals.list(id, status,
                PageUtils.offset(q), PageUtils.pageSize(q)).stream().map(CreditHistoryServiceImpl::appealView).toList()));
    }

    static AppealView appealView(CreditAppeal a) {
        return new AppealView(a.id, a.creditLogId, a.reason, a.status, a.result, a.createdAt);
    }
}
