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
public class OrderServiceImpl implements OrderService {
    private final OwnershipGuard guard;
    private final ExchangeOrderMapper orders;
    private final ItemMapper items;
    private final UserMapper users;
    private final ItemStateService states;
    private final DemandMapper demands;
    private final DemandMatchMapper matches;
    private final OrderEffects effects;
    private final TradeSupport support;

    public OrderServiceImpl(OwnershipGuard guard,
            ExchangeOrderMapper orders,
            ItemMapper items,
            UserMapper users,
            ItemStateService states,
            DemandMapper demands,
            DemandMatchMapper matches,
            OrderEffects effects,
            TradeSupport support) {
        this.guard = guard;
        this.orders = orders;
        this.items = items;
        this.users = users;
        this.states = states;
        this.demands = demands;
        this.matches = matches;
        this.effects = effects;
        this.support = support;
    }

    @Override
    @Idempotent(api = "API-010", readCommitted = true)
    @AuditLog(operation = "order.create", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderView> create(OrderCreateDto q) {
        var user = guard.requireVerifiedStudent();
        boolean exchange = "exchange".equals(q.tradeMode());
        isTrue((exchange || "consign".equals(q.tradeMode())) && exchange == (q.offerItemId() != null), PARAM_ERROR);
        isTrue(!q.itemId().equals(q.offerItemId()), SELF_ACTION);
        var rows = new TreeMap<Integer, Item>();
        rows.put(q.itemId(), null);
        if (exchange) rows.put(q.offerItemId(), null);
        rows.replaceAll((id, ignored) -> items.findForUpdate(id));
        var target = rows.get(q.itemId());
        isTrue(target != null, NOT_FOUND);
        isTrue(!user.userId().equals(target.ownerId), SELF_ACTION);
        for (var row : rows.values()) {
            isTrue(row != null && row.status == Statuses.Item.LIVE.code(), ITEM_LOCKED);
            isTrue(q.tradeMode().equals(row.tradeMode) && row.campus.equals(user.campus()), INVALID_STATE);
        }
        if (exchange) guard.requireOwner(rows.get(q.offerItemId()).ownerId, "item");
        else validatePrice(target.price);
        isTrue(users.creditBalance(user.userId()) >= 60, CREDIT_RESTRICTED);
        var o = new ExchangeOrder();
        o.orderNo = TradeSupport.number();
        o.itemId = target.id;
        o.offerItemId = q.offerItemId();
        o.fromUserId = user.userId();
        o.toUserId = target.ownerId;
        o.tradeMode = q.tradeMode();
        o.message = q.message();
        o.orderStatus = Statuses.Order.PENDING.code();
        o.demandId = q.demandId();
        if (o.demandId != null) {
            var d = demand(o);
            isTrue(target.campus.equals(d.campus) && (d.categoryId == null || d.categoryId.equals(target.categoryId))
                    && (d.courseId == null || d.courseId.equals(target.courseId))
                    && (d.specKey == null || Specification.key(d.specKey).equals(Specification.key(target.specKey))), SPEC_MISMATCH);
            budget(d, target.price);
            isTrue(matches.orderMatch(d.id, target.id, target.ownerId) == 1, SPEC_MISMATCH);
        }
        orders.insert(o);
        for (var row : rows.values()) states.reserve(row.id, row.ownerId, ItemStateService.LockSource.ORDER, o.id);
        support.notice("order", o.id, o.toUserId, "create", "收到流转申请");
        AuditContext.change(o.id, null, o.orderStatus, null);
        return Result.ok(new OrderView(o.id, o.orderNo, o.orderStatus, List.copyOf(rows.keySet())));
    }

    @Override
    @Idempotent(api = "API-011", readCommitted = true)
    @AuditLog(operation = "order.confirm", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderStatusView> confirm(OrderConfirmDto q) {
        var o = locked(q.orderId());
        guard.requireOwner(o.toUserId, "order");
        isTrue(o.orderStatus == Statuses.Order.PENDING.code(), INVALID_STATE);
        checkDeadline(o);
        if ("consign".equals(o.tradeMode)) {
            validatePrice(q.agreedPrice());
            o.agreedPrice = q.agreedPrice();
        } else isTrue(q.agreedPrice() == null, INVALID_AMOUNT);
        if (o.demandId != null) budget(demand(o), o.agreedPrice);
        support.notice("order", o.id, o.fromUserId, "confirm", "对方已确认，请核对条件并预约");
        return change(o, Statuses.Order.CONFIRMED, false);
    }

    @Override
    @Idempotent(api = "API-012", readCommitted = true)
    @AuditLog(operation = "order.cancel", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderStatusView> cancel(OrderCancelDto q) {
        var o = locked(q.orderId());
        isTrue(o.orderStatus <= Statuses.Order.HANDOVER.code() && untouched(o), INVALID_STATE);
        o.closeReason = q.reason();
        o.verifyTokenHash = null;
        effects.release(o);
        support.notice("order", o.id, other(o), "cancel", "流转已取消");
        return change(o, Statuses.Order.CANCELLED, false);
    }

    @Override
    @Idempotent(api = "API-013", readCommitted = true)
    @AuditLog(operation = "order.finish", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderStatusView> finish(OrderFinishDto q) {
        var o = locked(q.orderId());
        isTrue(o.orderStatus == Statuses.Order.COMPLETE.code() && o.fromVerifiedAt != null && o.toVerifiedAt != null, INVALID_STATE);
        AuditContext.change(o.id, o.orderStatus, o.orderStatus, null);
        return Result.ok(new OrderStatusView(o.id, o.orderStatus));
    }

    @Override
    @Idempotent(api = "API-033", readCommitted = true)
    @AuditLog(operation = "order.appoint", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<OrderStatusView> appoint(OrderAppointDto q) {
        var o = locked(q.orderId());
        checkDeadline(o);
        isTrue((o.orderStatus == Statuses.Order.CONFIRMED.code() || o.orderStatus == Statuses.Order.HANDOVER.code())
                && untouched(o), INVALID_STATE);
        if (o.demandId != null) isTrue(!q.appointmentAt().isAfter(demand(o).deadline), APPOINTMENT_CONFLICT);
        support.checkSlot(List.of(o.fromUserId, o.toUserId), q.appointmentAt(), q.tradePlace(),
                items.findById(o.itemId).campus, o.id, 0);
        if (!q.appointmentAt().equals(o.appointmentAt) || !q.tradePlace().equals(o.tradePlace)) {
            o.appointmentAt = q.appointmentAt();
            o.tradePlace = q.tradePlace();
            o.appointmentFromOk = o.appointmentToOk = 0;
            o.verifyTokenHash = null;
            o.verifyExpiresAt = null;
        }
        if (o.fromUserId.equals(UserContext.require().userId())) o.appointmentFromOk = 1;
        else o.appointmentToOk = 1;
        boolean ready = o.appointmentFromOk == 1 && o.appointmentToOk == 1;
        if (ready && o.verifyTokenHash == null) {
            o.verifyTokenHash = HashUtil.sha256(TradeSupport.number());
            o.verifyExpiresAt = o.appointmentAt.plusHours(24);
        }
        support.notice("order", o.id, other(o), "slot-" + HashUtil.sha256(o.appointmentAt + o.tradePlace).substring(0, 16),
                ready ? "预约已确认" : "请确认新预约");
        return change(o, ready ? Statuses.Order.HANDOVER : Statuses.Order.CONFIRMED,
                o.orderStatus == Statuses.Order.CONFIRMED.code());
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<OrderSummary>> my(OrderMyQuery q) {
        int uid = UserContext.require().userId();
        String role = q.getRole();
        if ("all".equals(role)) role = null;
        isTrue(role == null || "from".equals(role) || "to".equals(role), PARAM_ERROR);
        String filter = role;
        long total = orders.countOrders(uid, filter, q.getOrderStatus());
        return Result.ok(PageUtils.load(total, q, () -> orders.listOrders(uid, filter, q.getOrderStatus(),
                PageUtils.offset(q), PageUtils.pageSize(q)).stream().map(o -> new OrderSummary(o.id, o.orderNo,
                o.tradeMode, o.orderStatus, items.historicalTitle(o.itemId), o.appointmentAt, o.createdAt)).toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<OrderDetail> detail(OrderIdDto q) {
        var o = orders.findById(q.orderId());
        isTrue(o != null, NOT_FOUND);
        guard.requireParticipant(o.fromUserId, o.toUserId);
        var a = support.alias(o.fromUserId);
        var b = support.alias(o.toUserId);
        boolean delivery = o.orderStatus >= Statuses.Order.HANDOVER.code();
        return Result.ok(new OrderDetail(o.id, o.orderNo, o.tradeMode, o.agreedPrice, o.orderStatus,
                support.summary(o.itemId), support.summary(o.offerItemId), o.appointmentAt, o.tradePlace,
                List.of(a,b), List.of(new ConfirmFlag(a, delivery ? o.fromVerifiedAt != null : o.appointmentFromOk == 1),
                new ConfirmFlag(b, delivery ? o.toVerifiedAt != null : o.appointmentToOk == 1)), o.message, o.closeReason));
    }

    private ExchangeOrder locked(int id) {
        guard.requireVerifiedStudent();
        var o = orders.findForUpdate(id);
        isTrue(o != null, NOT_FOUND);
        guard.requireParticipant(o.fromUserId, o.toUserId);
        return o;
    }

    private static boolean untouched(ExchangeOrder o) {
        return o.fromVerifiedAt == null && o.toVerifiedAt == null;
    }

    private int other(ExchangeOrder o) {
        return o.fromUserId.equals(UserContext.require().userId()) ? o.toUserId : o.fromUserId;
    }

    private static void checkDeadline(ExchangeOrder o) {
        isTrue(!OrderVerificationServiceImpl.TIMEOUT_CLOSE_REASON.equals(o.closeReason)
                && switch (Statuses.Order.values()[o.orderStatus]) {
                    case PENDING -> TimeUtil.inFuture(o.createdAt.plusHours(24));
                    case CONFIRMED -> TimeUtil.inFuture(o.updatedAt.plusHours(24));
                    case HANDOVER -> TimeUtil.inFuture(o.verifyExpiresAt);
                    default -> true;
                }, APPOINTMENT_EXPIRED);
    }

    private static void validatePrice(java.math.BigDecimal price) {
        isTrue(price != null && price.signum() > 0 && price.scale() <= 2
                && price.compareTo(new java.math.BigDecimal("99999999.99")) <= 0, INVALID_AMOUNT);
    }

    private Demand demand(ExchangeOrder o) {
        var d = demands.findForUpdate(o.demandId);
        isTrue(d != null && d.userId.equals(o.fromUserId) && d.status == Statuses.Demand.OPEN.code()
                && TimeUtil.inFuture(d.deadline), DEMAND_EXPIRED);
        return d;
    }

    private static void budget(Demand d, java.math.BigDecimal price) {
        if (price != null) isTrue((d.budgetMin == null || price.compareTo(d.budgetMin) >= 0)
                && (d.budgetMax == null || price.compareTo(d.budgetMax) <= 0), SPEC_MISMATCH);
    }

    private Result<OrderStatusView> change(ExchangeOrder o, Statuses.Order next, boolean keepTime) {
        AuditContext.change(o.id, o.orderStatus, next.code(), null);
        o.orderStatus = next.code();
        isTrue(orders.change(o, keepTime) == 1, INVALID_STATE);
        return Result.ok(new OrderStatusView(o.id, o.orderStatus));
    }
}
