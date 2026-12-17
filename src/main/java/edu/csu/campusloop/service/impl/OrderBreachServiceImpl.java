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
public class OrderBreachServiceImpl implements OrderBreachService {
    private final OwnershipGuard guard;
    private final ExchangeOrderMapper orders;
    private final TradeSupport support;
    private final CreditService credit;

    public OrderBreachServiceImpl(OwnershipGuard guard,
            ExchangeOrderMapper orders,
            TradeSupport support,
            CreditService credit) {
        this.guard = guard;
        this.orders = orders;
        this.support = support;
        this.credit = credit;
    }

    @Override
    @Idempotent(api = "API-EXT-NOSHOW", readCommitted = true)
    @AuditLog(operation = "order.breach", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderStatusView> confirmBreach(BreachDto q) {
        guard.requireAdmin();
        var o = orders.findForUpdate(q.orderId());
        isTrue(o != null, NOT_FOUND);
        // 仅对双方已约定、未交付且已关闭的订单认定责任，不再操作已释放的物品。
        isTrue(o.orderStatus == Statuses.Order.CANCELLED.code() && o.appointmentAt != null
                && o.appointmentFromOk == 1 && o.appointmentToOk == 1
                && !o.appointmentAt.isAfter(TimeUtil.now()) && !o.updatedAt.isBefore(o.appointmentAt)
                && o.fromVerifiedAt == null && o.toVerifiedAt == null, INVALID_STATE);
        boolean from = "from".equals(q.party());
        int liable = from ? o.fromUserId : o.toUserId;
        o.closeReason = (from ? "发起方" : "物主") + "爽约，依据：" + q.evidence().strip();
        o.orderStatus = Statuses.Order.BREACH.code();
        isTrue(orders.change(o, false) == 1, INVALID_STATE);
        credit.apply(new CreditEvent("order:" + o.id + ":" + liable + ":noshow", liable, "no_show",
                support.delta("no_show"), "breach", o.id, "面交爽约，经管理员核实"));
        for (int uid : List.of(o.fromUserId, o.toUserId)) support.notice("order",o.id,uid,"breach","爽约认定已完成");
        AuditContext.change(o.id, Statuses.Order.CANCELLED.code(), o.orderStatus, null,
                "party=" + q.party() + ", evidenceSha256=" + HashUtil.sha256(q.evidence().strip()));
        return Result.ok(new OrderStatusView(o.id, o.orderStatus));
    }


}
