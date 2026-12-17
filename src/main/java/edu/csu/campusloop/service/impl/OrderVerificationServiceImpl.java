package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.FileTokens;
import edu.csu.campusloop.common.OrderVerificationArchive;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.OrderVerifyDto;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.service.OrderVerificationService;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.VerifyView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderVerificationServiceImpl implements OrderVerificationService {
    static final String TIMEOUT_CLOSE_REASON = "系统自动超时关闭";
    private static final int WAITING_HANDOVER = Statuses.Order.HANDOVER.code();
    private static final int COMPLETED = Statuses.Order.COMPLETE.code();
    private final ExchangeOrderMapper orders;
    private final OwnershipGuard ownership;
    private final OrderVerificationArchive archive;
    private final OrderEffects effects;
    private final FileTokens tokens;

    public OrderVerificationServiceImpl(ExchangeOrderMapper orders, OwnershipGuard ownership,
                                        OrderVerificationArchive archive, OrderEffects effects, FileTokens tokens) {
        this.orders = orders;
        this.ownership = ownership;
        this.archive = archive;
        this.effects = effects;
        this.tokens = tokens;
    }

    @Override
    @Idempotent(api = "API-034")
    @AuditLog(operation = "order.verify", bizType = "order")
    @Transactional(rollbackFor = Exception.class)
    public Result<VerifyView> verify(OrderVerifyDto input) {
        var user = ownership.requireVerifiedStudent();
        var order = orders.findForUpdate(input.orderId());
        BizException.isTrue(order != null, ResultCode.NOT_FOUND);
        ownership.requireParticipant(order.fromUserId, order.toUserId);

        VerifyView replay = archive.replay(order, input.verifyCode());
        if (replay != null) {
            AuditContext.change(order.id, order.orderStatus, order.orderStatus, null);
            return Result.ok(replay);
        }
        BizException.isTrue(!TIMEOUT_CLOSE_REASON.equals(order.closeReason), ResultCode.APPOINTMENT_EXPIRED);
        BizException.isTrue(order.orderStatus == WAITING_HANDOVER, ResultCode.INVALID_STATE);

        var now = TimeUtil.now().withNano(0);
        BizException.isTrue(order.verifyExpiresAt != null && order.verifyExpiresAt.isAfter(now) &&
                tokens.matchesHandover("order", order.id, order.verifyTokenHash, order.verifyExpiresAt, input.verifyCode()), ResultCode.INVALID_VERIFY_TOKEN);
        boolean fromParty = user.userId().equals(order.fromUserId);
        BizException.isTrue(orders.verifyParty(order.id, fromParty, now) == 1, ResultCode.INVALID_STATE);
        boolean both = fromParty ? order.toVerifiedAt != null : order.fromVerifiedAt != null;
        int nextStatus = both ? COMPLETED : WAITING_HANDOVER;

        if (both) {
            BizException.isTrue(orders.finishSignoff(order.id, now) == 1, ResultCode.INVALID_STATE);
            effects.complete(order, now);
        }
        var firstResponse = new VerifyView(order.id, nextStatus, true, both, null, null);
        archive.save(order, input.verifyCode(), firstResponse);
        AuditContext.change(order.id, WAITING_HANDOVER, nextStatus, null);
        return Result.ok(firstResponse);
    }
}
