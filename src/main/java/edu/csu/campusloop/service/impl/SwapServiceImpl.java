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
public class SwapServiceImpl implements SwapService {
    private final OwnershipGuard guard;
    private final ItemMapper items;
    private final SwapGroupMapper groups;
    private final SwapMemberMapper members;
    private final ItemStateService states;
    private final CreditService credit;
    private final UserMapper users;
    private final FileTokens tokens;
    private final TradeSupport support;
    private final SwapLifecycle lifecycle;

    public SwapServiceImpl(OwnershipGuard guard,
            ItemMapper items,
            SwapGroupMapper groups,
            SwapMemberMapper members,
            ItemStateService states,
            CreditService credit,
            UserMapper users,
            FileTokens tokens,
            TradeSupport support,
            SwapLifecycle lifecycle) {
        this.guard = guard;
        this.items = items;
        this.groups = groups;
        this.members = members;
        this.states = states;
        this.credit = credit;
        this.users = users;
        this.tokens = tokens;
        this.support = support;
        this.lifecycle = lifecycle;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<SwapCandidate>> candidates(SwapCandidateQuery q) {
        var u = guard.requireVerifiedStudent();
        isTrue(q.campus().equals(u.campus()), FORBIDDEN);
        return Result.ok(groups.mine(u.userId(), q.campus(), q.itemId()).stream().map(g -> {
            var team = team(g);
            return new SwapCandidate(g.id, g.groupNo, g.status, team.count(),
                    support.summary(team.me.giveItemId), support.summary(team.me.receiveItemId),
                    team.rows.stream().map(m -> support.alias(m.userId)).toList(), "三方期望物品与下一方标题匹配");
        }).toList());
    }

    @Override
    @Idempotent(api = "API-105-match", readCommitted = true)
    @AuditLog(operation = "swap.match", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> match(SwapCandidateQuery q) {
        var u = guard.requireVerifiedStudent();
        isTrue(q.campus().equals(u.campus()), FORBIDDEN);
        isTrue(users.creditBalance(u.userId()) >= 60, CREDIT_RESTRICTED);
        String cycle = items.cycleStart(u.userId(), q.itemId(), q.campus());
        isTrue(cycle != null, INVALID_SWAP_CYCLE);
        var ids = Arrays.stream(cycle.split(",")).map(Integer::valueOf).toList();
        var map = lockItems(ids);
        var g = new SwapGroup();
        g.campus = u.campus();
        g.groupNo = TradeSupport.number();
        g.status = Statuses.Swap.PENDING.code();
        groups.insert(g);
        var rows = new ArrayList<SwapMember>();
        for (int i = 0; i < 3; i++) {
            var m = new SwapMember();
            m.groupId = g.id;
            m.giveItemId = m.activeItemId = ids.get(i);
            m.receiveItemId = ids.get((i + 1) % 3);
            m.userId = map.get(m.giveItemId).ownerId;
            m.confirmed = m.appointmentOk = 0;
            rows.add(m);
        }
        validate(rows, map, g.campus);
        isTrue(rows.getFirst().userId.equals(u.userId()), FORBIDDEN);
        try {
            for (var m : rows) {
                members.insert(m);
                support.notice("swap", g.id, m.userId, "match", "找到三人换物候选");
            }
        } catch (org.springframework.dao.DuplicateKeyException conflict) {
            throw new BizException(ITEM_LOCKED);
        }
        AuditContext.change(g.id, null, g.status, null);
        return view(new Team(g, rows, rows.getFirst()));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<SwapView> detail(SwapArriveDto q) {
        guard.requireVerifiedStudent();
        return view(team(groups.findById(q.groupId())));
    }

    @Override
    @Idempotent(api = "API-106", readCommitted = true)
    @AuditLog(operation = "swap.confirm", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> confirm(SwapConfirmDto q) {
        var t = locked(q.groupId());
        isTrue(t.me.giveItemId.equals(q.giveItemId()) && t.me.receiveItemId.equals(q.receiveItemId()), INVALID_SWAP_CYCLE);
        isTrue(t.g.status <= Statuses.Swap.LOCKED.code(), INVALID_STATE);
        if (t.me.confirmed == 1) return save(t, t.g.status);
        isTrue(users.creditBalance(t.me.userId) >= 60, CREDIT_RESTRICTED);
        t.me.confirmed = 1;
        int old = t.g.status;
        if (t.count() == 3) {
            var map = lockItems(t.ids());
            validate(t.rows, map, t.g.campus);
            for (var item : map.values()) {
                states.reserve(item.id, item.ownerId, ItemStateService.LockSource.SWAP, t.g.id);
                support.notice("swap", t.g.id, item.ownerId, "locked", "三方已确认，请共同预约");
            }
            t.g.status = Statuses.Swap.LOCKED.code();
        }
        return save(t, old);
    }

    @Override
    @Idempotent(api = "API-107", readCommitted = true)
    @AuditLog(operation = "swap.cancel", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> cancel(SwapCancelDto q) {
        guard.requireVerifiedStudent();
        var t = team(groups.findForUpdate(q.groupId()));
        int old = t.g.status;
        lifecycle.cancel(t.g, t.rows, q.reason());
        AuditContext.change(t.g.id, old, t.g.status, null);
        return view(t);
    }

    @Override
    @Idempotent(api = "API-108", readCommitted = true)
    @AuditLog(operation = "swap.appoint", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> appoint(SwapAppointDto q) {
        var t = locked(q.groupId());
        var g = t.g;
        int old = g.status;
        isTrue((old == Statuses.Swap.LOCKED.code() || old == Statuses.Swap.HANDOVER.code())
                && t.rows.stream().noneMatch(m -> m.verifiedAt != null), INVALID_STATE);
        support.checkSlot(t.rows.stream().map(m -> m.userId).toList(), q.appointmentAt(), q.tradePlace(), g.campus, 0, g.id);
        if (!q.appointmentAt().equals(g.appointmentAt) || !q.tradePlace().equals(g.tradePlace)) {
            g.appointmentAt = q.appointmentAt();
            g.tradePlace = q.tradePlace();
            g.status = Statuses.Swap.LOCKED.code();
            g.verifyTokenHash = null;
            g.verifyExpiresAt = null;
            for (var m : t.rows) {
                m.appointmentOk = 0;
                m.arrivedAt = null;
                if (m != t.me) support.notice("swap", g.id, m.userId,
                        "slot-" + HashUtil.sha256(g.appointmentAt + g.tradePlace).substring(0,16), "请确认三人换物预约");
            }
        }
        t.me.appointmentOk = 1;
        if (t.rows.stream().allMatch(m -> m.appointmentOk == 1) && g.verifyTokenHash == null) {
            g.status = Statuses.Swap.HANDOVER.code();
            g.verifyTokenHash = HashUtil.sha256(TradeSupport.number());
            g.verifyExpiresAt = g.appointmentAt.plusHours(24);
            for (var m : t.rows) support.notice("swap", g.id, m.userId, "ready-" + g.verifyTokenHash.substring(0,12), "三方已确认预约");
        }
        return save(t, old);
    }

    @Override
    @Idempotent(api = "API-109", readCommitted = true)
    @AuditLog(operation = "swap.arrive", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> arrive(SwapArriveDto q) {
        var t = locked(q.groupId());
        isTrue(t.g.status == Statuses.Swap.HANDOVER.code(), INVALID_STATE);
        if (t.me.arrivedAt == null) t.me.arrivedAt = TimeUtil.now();
        return save(t, t.g.status);
    }

    @Override
    @Idempotent(api = "API-111", readCommitted = true)
    @AuditLog(operation = "swap.verify", bizType = "swap")
    @Transactional(rollbackFor = Exception.class)
    public Result<SwapView> verify(SwapVerifyDto q) {
        var t = locked(q.groupId());
        var g = t.g;
        int old = g.status;
        isTrue(old == Statuses.Swap.HANDOVER.code() && t.rows.stream().allMatch(m -> m.arrivedAt != null), INVALID_STATE);
        isTrue(TimeUtil.inFuture(g.verifyExpiresAt) && tokens.matchesHandover("swap", g.id, g.verifyTokenHash,
                g.verifyExpiresAt, q.verifyCode()), INVALID_VERIFY_TOKEN);
        if (t.me.verifiedAt == null) t.me.verifiedAt = TimeUtil.now();
        if (t.rows.stream().allMatch(m -> m.verifiedAt != null)) {
            states.resolve(t.ids(), ItemStateService.LockSource.SWAP, g.id, Statuses.Item.COMPLETE);
            g.status = Statuses.Swap.COMPLETE.code();
            g.finishedAt = TimeUtil.now().withNano(0);
            g.verifyTokenHash = null;
            int delta = support.delta("complete");
            for (var m : t.rows) {
                m.activeItemId = null;
                credit.apply(new CreditEvent("swap:" + g.id + ":" + m.userId + ":complete",
                        m.userId, "complete", delta, "finish", g.id, "三人换物完成"));
                support.notice("swap", g.id, m.userId, "finish", "三人换物已完成");
            }
        }
        return save(t, old);
    }

    private record Team(SwapGroup g, List<SwapMember> rows, SwapMember me) {
        int count() {
            return rows.stream().mapToInt(m -> m.confirmed).sum();
        }

        List<Integer> ids() {
            return rows.stream().map(m -> m.giveItemId).toList();
        }
    }

    private Team team(SwapGroup g) {
        isTrue(g != null, NOT_FOUND);
        var rows = members.members(g.id);
        var me = rows.stream().filter(m -> m.userId.equals(UserContext.require().userId()))
                .findFirst().orElseThrow(() -> new BizException(FORBIDDEN));
        isTrue(rows.size() == 3, INVALID_SWAP_CYCLE);
        return new Team(g, rows, me);
    }

    private Team locked(int id) {
        guard.requireVerifiedStudent();
        var t = team(groups.findForUpdate(id));
        isTrue(!SwapLifecycle.expired(t.g, TimeUtil.now()), APPOINTMENT_EXPIRED);
        return t;
    }

    private Map<Integer,Item> lockItems(List<Integer> ids) {
        var map = new TreeMap<Integer,Item>();
        for (int id : new TreeSet<>(ids)) {
            var row = items.findForUpdate(id);
            isTrue(row != null && row.status == Statuses.Item.LIVE.code(), ITEM_LOCKED);
            map.put(id, row);
        }
        return map;
    }

    private void validate(List<SwapMember> rows, Map<Integer,Item> map, String campus) {
        isTrue(map.size() == 3 && rows.stream().map(m -> m.userId).distinct().count() == 3
                && rows.stream().map(m -> m.receiveItemId).distinct().count() == 3, INVALID_SWAP_CYCLE);
        for (var m : rows) {
            var give = map.get(m.giveItemId);
            var receive = map.get(m.receiveItemId);
            isTrue(give != receive && receive != null && give.ownerId.equals(m.userId)
                    && campus.equals(give.campus) && "exchange".equals(give.tradeMode)
                    && give.expectItem != null && !give.expectItem.isBlank()
                    && receive.title.toLowerCase(Locale.ROOT).contains(give.expectItem.strip().toLowerCase(Locale.ROOT)),
                    INVALID_SWAP_CYCLE);
            var user = users.findById(m.userId);
            isTrue(user != null && user.status == Statuses.User.ENABLED.code()
                    && Statuses.Verify.permitsStudentActivity(user.verifyStatus)
                    && campus.equals(user.campus) && user.creditScore >= 60, INVALID_SWAP_CYCLE);
        }
    }

    private Result<SwapView> save(Team t, int old) {
        for (var m : t.rows) members.change(m);
        groups.change(t.g, old == t.g.status);
        AuditContext.change(t.g.id, old, t.g.status, null);
        return view(t);
    }

    private Result<SwapView> view(Team t) {
        var g = t.g;
        var joined = new ArrayList<ConfirmFlag>();
        var booked = new ArrayList<ConfirmFlag>();
        var arrived = new ArrayList<ConfirmFlag>();
        var delivered = new ArrayList<ConfirmFlag>();
        for (var m : t.rows) {
            var alias = support.alias(m.userId);
            joined.add(new ConfirmFlag(alias, m.confirmed == 1));
            booked.add(new ConfirmFlag(alias, m.appointmentOk == 1));
            arrived.add(new ConfirmFlag(alias, m.arrivedAt != null));
            delivered.add(new ConfirmFlag(alias, m.verifiedAt != null));
        }
        return Result.ok(new SwapView(g.id, g.groupNo, g.status, t.count(), g.appointmentAt, g.tradePlace,
                g.status == Statuses.Swap.HANDOVER.code() ? arrived : joined, booked, arrived, delivered, g.cancelReason));
    }
}
