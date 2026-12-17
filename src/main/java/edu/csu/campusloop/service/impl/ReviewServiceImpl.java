package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.dto.ReviewSubmitDto;
import edu.csu.campusloop.entity.CreditLog;
import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.entity.Review;
import edu.csu.campusloop.entity.SwapGroup;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.mapper.ReviewMapper;
import edu.csu.campusloop.mapper.SwapGroupMapper;
import edu.csu.campusloop.mapper.SwapMemberMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.ReviewQuery;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.service.ReviewService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.ReviewPublicView;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * F06 履约评价。2026-12-15 确认的规则 02 在此落地：
 * 同一评价人→同一被评价人跨普通单与三人组统算；4—5 星好评距上次实际加分不足 168 小时仍保存但不加分；
 * 满 168 小时可再次加分。锁被评价人 user 行后读取最新一笔实际加分流水，串行记账；
 * 反方向评价独立计算；未加分评价不产生流水，因此不会重置窗口。
 */
@Service
public class ReviewServiceImpl implements ReviewService {
    private static final int REVIEW_WINDOW_DAYS = 7;
    private static final int GOOD_REVIEW_COOLDOWN_HOURS = 168;
    private static final int MAX_TAGS = 10;
    private static final int MAX_TAG_LENGTH = 32;

    private final TradeSupport support;
    private final edu.csu.campusloop.common.OwnershipGuard guard;
    private final ReviewMapper reviews;
    private final ExchangeOrderMapper orders;
    private final SwapGroupMapper swaps;
    private final SwapMemberMapper swapMembers;
    private final UserMapper users;
    private final SysDictMapper dictionary;
    private final CreditService credit;
    private final JsonUtil json;

    public ReviewServiceImpl(ReviewMapper reviews, ExchangeOrderMapper orders, SwapGroupMapper swaps,
                             SwapMemberMapper swapMembers, UserMapper users, SysDictMapper dictionary,
                             CreditService credit, JsonUtil json,
                             TradeSupport support, edu.csu.campusloop.common.OwnershipGuard guard) {
        this.support = support;
        this.guard = guard;
        this.reviews = reviews;
        this.orders = orders;
        this.swaps = swaps;
        this.swapMembers = swapMembers;
        this.users = users;
        this.dictionary = dictionary;
        this.credit = credit;
        this.json = json;
    }

    @Override
    @Idempotent(api = "API-025", readCommitted = true)
    @edu.csu.campusloop.common.AuditLog(operation = "review.submit", bizType = "review")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Result<ReviewPublicView> submit(ReviewSubmitDto input) {
        var actor = guard.requireVerifiedStudent();
        BizException.isTrue(input != null && input.rating() != null && input.rating() >= 1 && input.rating() <= 5,
                ResultCode.PARAM_ERROR);
        boolean hasOrder = input.orderId() != null;
        boolean hasSwap = input.swapGroupId() != null;
        BizException.isTrue(hasOrder ^ hasSwap, ResultCode.PARAM_ERROR);

        LocalDateTime now = TimeUtil.now();
        Integer toUserId;
        LocalDateTime finishedAt;
        if (hasOrder) {
            ExchangeOrder order = orders.findById(input.orderId());
            BizException.isTrue(order != null, ResultCode.NOT_FOUND);
            BizException.isTrue(order.orderStatus != null && order.orderStatus == Statuses.Order.COMPLETE.code(),
                    ResultCode.INVALID_STATE);
            boolean from = actor.userId().equals(order.fromUserId);
            boolean to = actor.userId().equals(order.toUserId);
            BizException.isTrue(from || to, ResultCode.FORBIDDEN);
            toUserId = from ? order.toUserId : order.fromUserId;
            finishedAt = order.finishedAt;
        } else {
            SwapGroup group = swaps.findById(input.swapGroupId());
            BizException.isTrue(group != null, ResultCode.NOT_FOUND);
            BizException.isTrue(group.status != null && group.status == Statuses.Swap.COMPLETE.code(),
                    ResultCode.INVALID_STATE);
            BizException.isTrue(swapMembers.hasMember(group.id, actor.userId()), ResultCode.FORBIDDEN);
            toUserId = reviews.findSwapProvider(group.id, actor.userId());
            // 三人组每人只评价向自己提供物品的一方；关系缺失属于业务状态不完整。
            BizException.isTrue(toUserId != null && !toUserId.equals(actor.userId()), ResultCode.INVALID_STATE);
            finishedAt = group.finishedAt;
        }
        BizException.isTrue(finishedAt != null, ResultCode.INVALID_STATE);
        BizException.isTrue(!now.isAfter(finishedAt.plusDays(REVIEW_WINDOW_DAYS)), ResultCode.REVIEW_EXPIRED);

        Review existing = hasOrder ? reviews.findByOrderAndFrom(input.orderId(), actor.userId())
                : reviews.findBySwapAndFrom(input.swapGroupId(), actor.userId());
        BizException.isTrue(existing == null, ResultCode.DUPLICATE_REVIEW);

        String content = plainContent(input.content());
        List<String> tags = cleanTags(input.tags());
        boolean goodReview = isGoodReview(input.rating());
        if (goodReview) {
            // 必须在 INSERT review 之前取得 user 行写锁：外键校验会给被引用 user 加 S 锁，
            // 若先插入再升级为 FOR UPDATE X 锁，两个同向并发好评会各持 S 锁互等而死锁。
            // 涉及的评价人与被评价人按 id 升序加锁，也避免 A→B 与 B→A 同时并发时的环形等待；
            // 两方向仍各自只读取 from=当前评价人、to=当前被评价人的流水，窗口互不影响。
            lockParticipants(actor.userId(), toUserId);
        }
        var row = new Review();
        row.orderId = hasOrder ? input.orderId() : null;
        row.swapGroupId = hasSwap ? input.swapGroupId() : null;
        row.fromUserId = actor.userId();
        row.toUserId = toUserId;
        row.rating = input.rating();
        row.tagsJson = tags.isEmpty() ? null : json.toJson(tags);
        row.content = content;
        try {
            BizException.isTrue(reviews.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException duplicate) {
            // uk_order_from / uk_swap_from：不同幂等键的并发重复评价只允许一条，事务连同积分一起回滚。
            throw new BizException(ResultCode.DUPLICATE_REVIEW);
        }

        if (goodReview) {
            // 已持有参与双方 user 行锁；READ COMMITTED 保证等锁后读到前一笔已提交的加分流水与评价。
            CreditLog previous = reviews.findLatestGoodReviewCredit(actor.userId(), toUserId);
            if (eligible(previous == null ? null : previous.createdAt, TimeUtil.now())) {
                awardGoodReview(row, toUserId);
            }
        }
        support.notice("review", row.id, toUserId, "received", "收到履约评价");
        edu.csu.campusloop.common.AuditContext.change(row.id, null, row.rating, null);
        return Result.ok(publicView(row, actor.userId(), content, tags));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<ReviewPublicView>> list(ReviewQuery query) {
        Integer target = query.getTargetUserId();
        BizException.isTrue(target != null && target > 0, ResultCode.PARAM_ERROR);
        long total = reviews.countPublic(target);
        List<ReviewPublicView> rows = new ArrayList<>();
        for (var row : PageUtils.load(total, query,
                () -> reviews.findPublic(target, PageUtils.offset(query), PageUtils.pageSize(query))).list()) {
            rows.add(new ReviewPublicView(row.rating(), parseTags(row.tagsJson()), row.content(),
                    row.reviewerAlias(), row.createdAt()));
        }
        return Result.ok(PageUtils.of(total, rows, query));
    }

    private boolean isGoodReview(int rating) {
        var rule = dictionary.findEnabled("credit_rule", "good_review");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode settings = json.parse(rule.valueJson, JsonNode.class);
        JsonNode minRating = settings.get("minRating");
        JsonNode delta = settings.get("delta");
        BizException.isTrue(delta != null && delta.isInt() && delta.intValue() > 0
                && (minRating == null || minRating.isInt()), ResultCode.SYSTEM_ERROR);
        int threshold = minRating == null ? 4 : minRating.intValue();
        return rating >= threshold && delta.intValue() > 0;
    }

    private void awardGoodReview(Review review, Integer toUserId) {
        JsonNode delta = json.parse(dictionary.findEnabled("credit_rule", "good_review").valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        // event_key 固定为 credit:review:{reviewId}；CreditService 以 uk_credit_event 兜底同评价只记一次。
        credit.apply(new CreditEvent("credit:review:" + review.id, toUserId, "good_review", delta.intValue(),
                "review", review.id, "收到好评"));
    }

    private void lockParticipants(Integer first, Integer second) {
        int low = Math.min(first, second);
        int high = Math.max(first, second);
        BizException.isTrue(users.findPublisherForUpdate(low) != null && users.findPublisherForUpdate(high) != null,
                ResultCode.SYSTEM_ERROR);
    }

    private ReviewPublicView publicView(Review row, Integer reviewerId, String content, List<String> tags) {
        // 提交响应只返回公开视图：评价人代号、评分、标签、内容与时间，不含真实姓名或联系方式。
        var reviewer = users.findById(reviewerId);
        Review saved = reviews.findById(row.id);
        return new ReviewPublicView(row.rating, tags, content, reviewer == null ? null : reviewer.publicAlias,
                saved != null && saved.createdAt != null ? saved.createdAt : TimeUtil.now());
    }

    private static String plainContent(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.strip();
        BizException.isTrue(text.length() <= 500, ResultCode.PARAM_ERROR);
        // 纯文字评价：拒绝 HTML 标签，前端输出仍统一转义。
        BizException.isTrue(!text.matches("(?s).*<\\s*/?\\s*[A-Za-z][^>]*>.*"), ResultCode.PARAM_ERROR);
        return text;
    }

    private static List<String> cleanTags(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        BizException.isTrue(raw.size() <= MAX_TAGS, ResultCode.PARAM_ERROR);
        var unique = new LinkedHashSet<String>();
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String tag = value.strip();
            BizException.isTrue(tag.length() <= MAX_TAG_LENGTH && !tag.matches("(?s).*<[^>]*>.*"), ResultCode.PARAM_ERROR);
            unique.add(tag);
        }
        return List.copyOf(unique);
    }

    private List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            String[] values = json.parse(raw, String[].class);
            return values == null ? List.of() : List.of(values);
        } catch (RuntimeException invalidStoredJson) {
            return List.of();
        }
    }

    static boolean eligible(LocalDateTime previous, LocalDateTime now) {
        return previous == null || !now.isBefore(previous.plusHours(GOOD_REVIEW_COOLDOWN_HOURS));
    }
}
