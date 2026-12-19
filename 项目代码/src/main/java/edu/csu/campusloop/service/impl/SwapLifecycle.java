package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.entity.*;
import edu.csu.campusloop.mapper.*;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SwapLifecycle {
    private final SwapGroupMapper groups;
    private final SwapMemberMapper members;
    private final ItemStateService states;
    private final TradeSupport support;
    private final NotifyOutboxService outbox;

    public SwapLifecycle(SwapGroupMapper groups, SwapMemberMapper members, ItemStateService states,
                         TradeSupport support, NotifyOutboxService outbox) {
        this.groups = groups;
        this.members = members;
        this.states = states;
        this.support = support;
        this.outbox = outbox;
    }

    static boolean expired(SwapGroup g, LocalDateTime now) {
        return g.status == Statuses.Swap.HANDOVER.code() ? g.verifyExpiresAt == null || !g.verifyExpiresAt.isAfter(now)
                : g.status <= Statuses.Swap.LOCKED.code() && !g.updatedAt.plusHours(24).isAfter(now);
    }

    @Transactional(rollbackFor = Exception.class)
    public void timeout(int id, LocalDateTime now) {
        var g = groups.findForUpdate(id);
        if (g == null || !expired(g, now)) return;
        var rows = members.members(id);
        if (rows.stream().anyMatch(m -> m.verifiedAt != null)) {
            for (int i = 0; i < rows.size(); ++i) {
                outbox.enqueue("swap:partial:" + id + (i == 0 ? "" : ":" + i), rows.get(i).userId,
                        "swap", "swap", id, new NotifyOutboxService.Payload("三人交接超时", "已部分核销，保留占用，请联系管理员核查。"));
            }
            return;
        }
        cancel(g, rows, "系统自动超时关闭");
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(SwapGroup g, List<SwapMember> rows, String reason) {
        BizException.isTrue(g.status <= Statuses.Swap.HANDOVER.code() && rows.size() == 3
                && rows.stream().noneMatch(m -> m.verifiedAt != null), ResultCode.INVALID_STATE);
        if (g.status != Statuses.Swap.PENDING.code()) {
            states.resolve(rows.stream().map(m -> m.giveItemId).toList(), ItemStateService.LockSource.SWAP,
                    g.id, Statuses.Item.LIVE);
        }
        g.cancelReason = reason;
        g.status = Statuses.Swap.CANCELLED.code();
        g.verifyTokenHash = null;
        groups.change(g, false);
        for (var m : rows) {
            m.activeItemId = null;
            members.change(m);
            support.notice("swap", g.id, m.userId, "cancel", "三人换物已取消");
        }
    }
}
