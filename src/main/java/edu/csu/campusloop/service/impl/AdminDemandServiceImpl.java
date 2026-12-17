package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.entity.Demand;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.service.AdminDemandService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.DemandAuditView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDemandServiceImpl implements AdminDemandService {
    private final DemandMapper demands;
    private final OwnershipGuard guard;
    private final TradeSupport support;
    private final DemandMatching matching;

    public AdminDemandServiceImpl(DemandMapper demands, OwnershipGuard guard, TradeSupport support,
                                  DemandMatching matching) {
        this.demands = demands;
        this.guard = guard;
        this.support = support;
        this.matching = matching;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<DemandAuditView>> pending(PageQuery query) {
        guard.requireAdmin();
        return Result.ok(PageUtils.load(demands.countPending(), query, () -> demands.pending(
                PageUtils.offset(query), PageUtils.pageSize(query)).stream().map(this::view).toList()));
    }

    @Override
    @Idempotent(api = "API-094", readCommitted = true)
    @AuditLog(operation = "demand.audit", bizType = "demand")
    @Transactional(rollbackFor = Exception.class)
    public Result<DemandAuditView> audit(DemandAuditDto q) {
        guard.requireAdmin();
        BizException.isTrue(q.pass() || q.remark() != null && !q.remark().isBlank(), ResultCode.PARAM_ERROR);
        var row = demands.findForUpdate(q.demandId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        BizException.isTrue(row.status == Statuses.Demand.PENDING.code(), ResultCode.INVALID_STATE);
        BizException.isTrue(!q.pass() || TimeUtil.inFuture(row.deadline), ResultCode.DEMAND_EXPIRED);
        row.status = (q.pass() ? Statuses.Demand.OPEN : Statuses.Demand.REJECTED).code();
        row.auditRemark = q.remark() == null ? null : q.remark().strip();
        BizException.isTrue(demands.audit(row) == 1, ResultCode.INVALID_STATE);
        if (q.pass()) matching.onDemand(row.id);
        support.notice("demand", row.id, row.userId, "audit-" + row.status + "-" + TradeSupport.number(),
                q.pass() ? "求物已公开" : "求物审核未通过");
        AuditContext.change(row.id, Statuses.Demand.PENDING.code(), row.status, null);
        return Result.ok(view(row));
    }

    private DemandAuditView view(Demand d) {
        return new DemandAuditView(d.id, d.demandType, d.courseId, d.title, d.specKey, d.campus,
                d.deadline, d.status, support.alias(d.userId), d.budgetMin, d.budgetMax, d.accessoryHint, d.description);
    }
}
