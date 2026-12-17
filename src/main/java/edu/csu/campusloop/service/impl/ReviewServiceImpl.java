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
public class ReviewServiceImpl implements ReviewService {
    private final OwnershipGuard guard;
    private final ProfileService profile;
    private final CreditService credit;
    private final UserMapper users;
    private final CreditLogMapper logs;
    private final CreditAppealMapper appeals;
    private final ReviewMapper reviews;
    private final ExchangeOrderMapper orders;
    private final SwapGroupMapper groups;
    private final SwapMemberMapper members;
    private final TradeSupport support;
    private final JsonUtil json;

    public ReviewServiceImpl(OwnershipGuard guard,
            ProfileService profile,
            CreditService credit,
            UserMapper users,
            CreditLogMapper logs,
            CreditAppealMapper appeals,
            ReviewMapper reviews,
            ExchangeOrderMapper orders,
            SwapGroupMapper groups,
            SwapMemberMapper members,
            TradeSupport support,
            JsonUtil json) {
        this.guard = guard;
        this.profile = profile;
        this.credit = credit;
        this.users = users;
        this.logs = logs;
        this.appeals = appeals;
        this.reviews = reviews;
        this.orders = orders;
        this.groups = groups;
        this.members = members;
        this.support = support;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<CreditLogView>> log(PageQuery q) {
        return profile.credit(q);
    }

    @Override
    @Idempotent(api = "API-025", readCommitted = true)
    @AuditLog(operation = "review.submit", bizType = "review")
    @Transactional(rollbackFor = Exception.class)
    public Result<ReviewPublicView> submit(ReviewSubmitDto q) {
        int uid = guard.requireVerifiedStudent().userId();
        isTrue((q.orderId() == null) != (q.swapGroupId() == null), PARAM_ERROR);
        isTrue(q.tags() == null || q.tags().size() <= 10 && q.tags().stream()
                .allMatch(tag -> tag != null && !tag.isBlank() && tag.length() <= 32), PARAM_ERROR);
        var r = new Review();
        r.fromUserId = uid;
        r.orderId = q.orderId();
        r.swapGroupId = q.swapGroupId();
        LocalDateTime finished;
        if (r.orderId != null) {
            var o = orders.findById(r.orderId);
            isTrue(o != null, NOT_FOUND);
            guard.requireParticipant(o.fromUserId, o.toUserId);
            isTrue(o.orderStatus == Statuses.Order.COMPLETE.code(), INVALID_STATE);
            r.toUserId = o.fromUserId == uid ? o.toUserId : o.fromUserId;
            finished = o.finishedAt;
        } else {
            var g = groups.findById(r.swapGroupId);
            isTrue(g != null, NOT_FOUND);
            guard.requireSwapMember(g.id);
            isTrue(g.status == Statuses.Swap.COMPLETE.code(), INVALID_STATE);
            var rows = members.members(g.id);
            var mine = rows.stream().filter(m -> m.userId == uid).findFirst().orElseThrow();
            r.toUserId = rows.stream().filter(m -> m.giveItemId.equals(mine.receiveItemId))
                    .findFirst().orElseThrow(() -> new BizException(INVALID_SWAP_CYCLE)).userId;
            finished = g.finishedAt;
        }
        // 固定加锁顺序也覆盖反向并发评价时外键对双方的共享锁。
        new TreeSet<>(List.of(uid, r.toUserId)).forEach(users::findPublisherForUpdate);
        isTrue(!reviews.submitted(uid, r.orderId, r.swapGroupId), DUPLICATE_REVIEW);
        var now = TimeUtil.now().withNano(0);
        isTrue(finished != null && !now.isBefore(finished) && !now.isAfter(finished.plusDays(7)), REVIEW_EXPIRED);
        r.rating = q.rating();
        r.content = q.content();
        r.tagsJson = json.toJson(q.tags() == null ? List.of() : q.tags());
        reviews.insert(r);
        if (r.rating >= 4 && eligible(logs.lastAward(uid, r.toUserId), now)) {
            credit.apply(new CreditEvent("credit:review:" + r.id, r.toUserId, "good_review",
                    support.delta("good_review"), "review", r.id, "收到履约好评"));
        }
        support.notice("review", r.id, r.toUserId, "received", "收到履约评价");
        AuditContext.change(r.id, null, r.rating, null);
        return Result.ok(view(reviews.findById(r.id)));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<ReviewPublicView>> list(ReviewQuery q) {
        var id = q.getTargetUserId();
        isTrue(id != null && id > 0, PARAM_ERROR);
        return Result.ok(PageUtils.load(reviews.total(id), q, () -> reviews.received(id, PageUtils.offset(q),
                PageUtils.pageSize(q)).stream().map(this::view).toList()));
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
                PageUtils.offset(q), PageUtils.pageSize(q)).stream().map(ReviewServiceImpl::appealView).toList()));
    }

    static boolean eligible(LocalDateTime previous, LocalDateTime now) {
        return previous == null || !now.isBefore(previous.plusHours(168));
    }

    private ReviewPublicView view(Review r) {
        return new ReviewPublicView(r.rating, r.tagsJson == null ? List.of() :
                Arrays.asList(json.parse(r.tagsJson, String[].class)), r.content, support.alias(r.fromUserId), r.createdAt);
    }

    static AppealView appealView(CreditAppeal a) {
        return new AppealView(a.id, a.creditLogId, a.reason, a.status, a.result, a.createdAt);
    }
}
