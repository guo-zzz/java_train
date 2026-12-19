package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.DemandIdDto;
import edu.csu.campusloop.dto.DemandPublishDto;
import edu.csu.campusloop.dto.DemandRespondDto;
import edu.csu.campusloop.dto.DemandUpdateDto;
import edu.csu.campusloop.dto.DemandWithdrawDto;
import edu.csu.campusloop.entity.Demand;
import edu.csu.campusloop.entity.DemandMatch;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.DemandQuery;
import edu.csu.campusloop.query.HotQuery;
import edu.csu.campusloop.service.DemandService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.DemandSummary;
import edu.csu.campusloop.vo.DemandView;
import edu.csu.campusloop.vo.HotDemandView;
import edu.csu.campusloop.vo.MatchView;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class DemandServiceImpl implements DemandService {
    private static final int PENDING = Statuses.Demand.PENDING.code();
    private static final int OPEN = Statuses.Demand.OPEN.code();
    private static final int EXPIRED = Statuses.Demand.EXPIRED.code();
    private static final int WITHDRAWN = Statuses.Demand.WITHDRAWN.code();
    private static final int ITEM_LIVE = Statuses.Item.LIVE.code();
    private static final int MATCH_NOTIFIED = Statuses.DemandMatch.NOTIFIED.code();
    private static final int CATEGORY_ENABLED = Statuses.Category.ENABLED.code();
    private static final int COURSE_ENABLED = Statuses.Course.ENABLED.code();
    private static final int DEMAND_COURSE = Statuses.DemandType.COURSE.code();
    private static final int DEMAND_CUSTOM = Statuses.DemandType.CUSTOM.code();
    private static final BigDecimal MAX_BUDGET = new BigDecimal("99999999.99");
    private static final int DEFAULT_HOT_LIMIT = 10;

    private final DemandMapper demands;
    private final DemandMatchMapper demandMatches;
    private final ItemMapper items;
    private final UserMapper users;
    private final CategoryMapper categories;
    private final CourseMapper courses;
    private final SysDictMapper dictionary;
    private final OwnershipGuard ownership;
    private final NotifyOutboxService outbox;
    private final CacheService cache;

    public DemandServiceImpl(DemandMapper demands, DemandMatchMapper demandMatches, ItemMapper items,
                             UserMapper users, CategoryMapper categories, CourseMapper courses,
                             SysDictMapper dictionary, OwnershipGuard ownership,
                             NotifyOutboxService outbox, CacheService cache) {
        this.demands = demands;
        this.demandMatches = demandMatches;
        this.items = items;
        this.users = users;
        this.categories = categories;
        this.courses = courses;
        this.dictionary = dictionary;
        this.ownership = ownership;
        this.outbox = outbox;
        this.cache = cache;
    }

    /** API-085：校验发布条件，命中相近需求时由 BizException.detail 返回明细。 */
    @Override
    @Idempotent(api = "API-085")
    @AuditLog(operation = "demand.publish", bizType = "demand")
    @Transactional(rollbackFor = Exception.class)
    public Result<DemandSummary> publish(DemandPublishDto input) {
        var user = ownership.requireVerifiedStudent();
        Integer credit = users.creditBalance(user.userId());
        BizException.isTrue(credit != null && credit >= 60, ResultCode.CREDIT_RESTRICTED);
        var now = TimeUtil.now();
        var row = validatedRow(input.demandType(), input.courseId(), input.categoryId(), input.title(),
                input.specKey(), input.budgetMin(), input.budgetMax(), input.campus(), input.deadline(),
                input.accessoryHint(), input.description(), now);
        List<DemandSummary> similar = demands.findSimilar(user.userId(), row.campus, row.categoryId, row.courseId,
                row.specKey, null, now);
        if (!similar.isEmpty() && !Boolean.TRUE.equals(input.confirmSimilar())) {
            throw new BizException(ResultCode.SIMILAR_DEMAND, similar);
        }
        row.userId = user.userId();
        row.status = PENDING;
        BizException.isTrue(demands.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
        AuditContext.change(row.id, null, PENDING, null);
        return Result.ok(summary(row.id));
    }

    /** API-086：本人修改后重新待审，旧 audit_remark 清空，匹配与首次响应时间保持不变。 */
    @Override
    @Idempotent(api = "API-086")
    @AuditLog(operation = "demand.update", bizType = "demand")
    @Transactional(rollbackFor = Exception.class)
    public Result<DemandSummary> update(DemandUpdateDto input) {
        var user = ownership.requireVerifiedStudent();
        var now = TimeUtil.now();
        var current = demands.findForUpdate(input.demandId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(current.userId), ResultCode.FORBIDDEN);
        BizException.isTrue(current.status != null, ResultCode.INVALID_STATE);
        BizException.isTrue(current.status != EXPIRED
                && !(current.status == OPEN
                && (current.deadline == null || !current.deadline.isAfter(now))), ResultCode.DEMAND_EXPIRED);
        BizException.isTrue(current.status == PENDING || current.status == OPEN, ResultCode.INVALID_STATE);

        var row = validatedRow(input.demandType(), input.courseId(), input.categoryId(), input.title(),
                input.specKey(), input.budgetMin(), input.budgetMax(), input.campus(), input.deadline(),
                input.accessoryHint(), input.description(), now);
        List<DemandSummary> similar = demands.findSimilar(user.userId(), row.campus, row.categoryId, row.courseId,
                row.specKey, current.id, now);
        if (!similar.isEmpty() && !Boolean.TRUE.equals(input.confirmSimilar())) {
            throw new BizException(ResultCode.SIMILAR_DEMAND, similar);
        }
        row.id = current.id;
        row.userId = user.userId();
        BizException.isTrue(demands.updateSubmission(row, current.status) == 1, ResultCode.INVALID_STATE);
        AuditContext.change(current.id, current.status, PENDING, null);
        var keys = new LinkedHashSet<String>();
        addHotCacheKeys(keys, current.campus, current.categoryId);
        addHotCacheKeys(keys, row.campus, row.categoryId);
        evictHotAfterCommit(cache, keys);
        return Result.ok(summary(current.id));
    }

    /** API-087：撤回前失效有效匹配，并为每个有效供给人各写一条撤回通知。 */
    @Override
    @Idempotent(api = "API-087")
    @AuditLog(operation = "demand.withdraw", bizType = "demand")
    @Transactional(rollbackFor = Exception.class)
    public Result<DemandSummary> withdraw(DemandWithdrawDto input) {
        var user = UserContext.require();
        var current = demands.findForUpdate(input.demandId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(current.userId), ResultCode.FORBIDDEN);
        BizException.isTrue(current.status != null
                && (current.status == PENDING || current.status == OPEN), ResultCode.INVALID_STATE);

        List<Integer> suppliers = demandMatches.activeSupplierIds(current.id);
        demandMatches.invalidate(current.id, null);
        String reason = optional(input.reason());
        String content = "你响应的求物需求已被发起人撤回。";
        if (reason != null) {
            content = content + "原因：" + reason;
        }
        for (Integer supplier : suppliers) {
            outbox.enqueue("demand:withdraw:" + current.id + ":" + supplier, supplier, "demand",
                    "demand", current.id,
                    new NotifyOutboxService.Payload("求物需求已撤回", content));
        }
        BizException.isTrue(demands.withdraw(current.id, user.userId(), current.status) == 1,
                ResultCode.INVALID_STATE);
        AuditContext.change(current.id, current.status, WITHDRAWN, null, reason);
        var keys = new LinkedHashSet<String>();
        addHotCacheKeys(keys, current.campus, current.categoryId);
        evictHotAfterCommit(cache, keys);
        return Result.ok(summary(current.id));
    }

    /** API-088：scope 严格为 hot/mine；hot 公开只出有效需求，mine 只出本人全部状态。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<DemandSummary>> list(DemandQuery query) {
        String scope = query == null ? null : query.getScope();
        BizException.isTrue("hot".equals(scope) || "mine".equals(scope), ResultCode.PARAM_ERROR);
        String campus = optional(query.getCampus());
        Integer categoryId = query.getCategoryId();
        if ("hot".equals(scope)) {
            var now = TimeUtil.now();
            long total = demands.countPublic(campus, categoryId, now);
            return Result.ok(PageUtils.load(total, query, () -> demands.findPublic(UserContext.current() == null ? null : UserContext.current().userId(), campus, categoryId, now,
                    PageUtils.offset(query), PageUtils.pageSize(query))));
        }
        var user = UserContext.require();
        long total = demands.countMine(user.userId(), campus, categoryId);
        return Result.ok(PageUtils.load(total, query, () -> demands.findMine(user.userId(), campus,
                categoryId, PageUtils.offset(query), PageUtils.pageSize(query))));
    }

    /** API-089：有效需求公开可读，本人可读自己的任意状态，管理员不额外放开。 */
    @Override
    @Transactional(readOnly = true)
    public Result<DemandView> detail(DemandIdDto input) {
        var demand = demands.findById(input.demandId());
        BizException.isTrue(demand != null, ResultCode.NOT_FOUND);
        var viewer = UserContext.current();
        boolean owner = viewer != null && viewer.userId().equals(demand.userId);
        var now = TimeUtil.now();
        boolean publicVisible = demand.status != null && demand.status == OPEN
                && demand.deadline != null && demand.deadline.isAfter(now);
        BizException.isTrue(owner || publicVisible, ResultCode.NOT_FOUND);
        var requester = users.findById(demand.userId);
        String requesterAlias = requester == null ? null : requester.publicAlias;
        return Result.ok(new DemandView(demand.id, demand.demandType, demand.courseId, demand.title,
                demand.specKey, demand.campus, demand.deadline, demand.status, requesterAlias,
                demand.categoryId, demand.budgetMin, demand.budgetMax, demand.accessoryHint,
                demand.description, demand.createdAt, owner ? demand.auditRemark : null));
    }

    /** API-090：Redis 仅做读穿加速，miss 或缓存异常时按真实有效需求聚合。 */
    @Override
    public Result<List<HotDemandView>> hot(HotQuery query) {
        BizException.isTrue(query != null, ResultCode.PARAM_ERROR);
        BizException.isTrue(query.campus() != null && !query.campus().isBlank(), ResultCode.PARAM_ERROR);
        BizException.isTrue(query.categoryId() == null || query.categoryId() > 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(query.limit() == null || query.limit() >= 1 && query.limit() <= 50,
                ResultCode.PARAM_ERROR);
        String campus = query.campus().strip();
        Integer categoryId = query.categoryId();
        String key = RedisKeys.hotDemand(campus, categoryId == null ? 0 : categoryId);
        HotDemandView[] cached = cache.getJson(key, HotDemandView[].class);
        List<HotDemandView> rows;
        if (cached != null) {
            rows = List.of(cached);
        } else {
            rows = demands.findHot(campus, categoryId, TimeUtil.now());
            cache.setJson(key, rows, RedisKeys.DEMAND_TTL);
        }
        int limit = query.limit() == null ? DEFAULT_HOT_LIMIT : query.limit();
        return Result.ok(rows.size() <= limit ? rows : rows.subList(0, limit));
    }

    /** API-091：我有这件，按唯一键去重；新匹配才写首次响应、通知和新建审计。 */
    @Override
    @Idempotent(api = "API-091")
    @AuditLog(operation = "demand.respond", bizType = "demand_match")
    @Transactional(rollbackFor = Exception.class)
    public Result<MatchView> respond(DemandRespondDto input) {
        var user = ownership.requireVerifiedStudent();
        var now = TimeUtil.now();
        var demand = demands.findForUpdate(input.demandId());
        BizException.isTrue(demand != null, ResultCode.NOT_FOUND);
        BizException.isTrue(demand.status != null && demand.status == OPEN
                && demand.deadline != null && demand.deadline.isAfter(now), ResultCode.DEMAND_EXPIRED);
        BizException.isTrue(!user.userId().equals(demand.userId), ResultCode.SELF_ACTION);

        var item = items.findById(input.itemId());
        BizException.isTrue(item != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(item.ownerId), ResultCode.FORBIDDEN);
        BizException.isTrue(item.status != null && item.status == ITEM_LIVE, ResultCode.ITEM_LOCKED);
        BizException.isTrue(compatible(item, demand), ResultCode.SPEC_MISMATCH);

        DemandMatch existing = demandMatches.findByDemandAndItem(demand.id, item.id);
        if (existing != null) {
            demands.markFirstResponse(demand.id, now);
            AuditContext.change(existing.id, existing.status, existing.status, null);
            return Result.ok(matchView(existing.id));
        }

        var row = new DemandMatch();
        row.demandId = demand.id;
        row.itemId = item.id;
        row.supplierId = user.userId();
        row.source = Statuses.MatchSource.VOLUNTARY.code();
        row.status = MATCH_NOTIFIED;
        row.matchReason = matchReason(item, demand, input.note());
        try {
            BizException.isTrue(demandMatches.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException duplicate) {
            DemandMatch concurrent = demandMatches.findByDemandAndItemForUpdate(demand.id, item.id);
            BizException.isTrue(concurrent != null, ResultCode.SYSTEM_ERROR);
            AuditContext.change(concurrent.id, concurrent.status, concurrent.status, null);
            return Result.ok(matchView(concurrent.id));
        }
        demands.markFirstResponse(demand.id, now);
        outbox.enqueue("demand:respond:" + row.id, demand.userId, "demand", "demand_match", row.id,
                new NotifyOutboxService.Payload("求物有新响应", "有用户响应了你的求物需求，请前往查看。"));
        AuditContext.change(row.id, null, MATCH_NOTIFIED, null);
        return Result.ok(matchView(row.id));
    }

    private Demand validatedRow(Integer demandType, Integer courseId, Integer categoryId, String rawTitle,
                                String rawSpecKey, BigDecimal budgetMin, BigDecimal budgetMax, String rawCampus,
                                LocalDateTime deadline, String rawAccessoryHint, String rawDescription,
                                LocalDateTime now) {
        BizException.isTrue(demandType != null && (demandType == DEMAND_COURSE || demandType == DEMAND_CUSTOM),
                ResultCode.PARAM_ERROR);
        String title = rawTitle == null ? null : rawTitle.strip();
        BizException.isTrue(title != null && title.length() >= 4 && title.length() <= 40,
                ResultCode.PARAM_ERROR);
        String specKey = rawSpecKey == null ? null : rawSpecKey.strip();
        BizException.isTrue(specKey != null && !specKey.isEmpty() && specKey.length() <= 120,
                ResultCode.PARAM_ERROR);
        String campus = rawCampus == null ? null : rawCampus.strip();
        BizException.isTrue(campus != null && !campus.isEmpty() && campus.length() <= 32,
                ResultCode.PARAM_ERROR);
        BizException.isTrue(dictionary.findEnabled("campus", campus) != null, ResultCode.PARAM_ERROR);
        BizException.isTrue(categoryId != null && categoryId > 0, ResultCode.PARAM_ERROR);
        var category = categories.findById(categoryId);
        BizException.isTrue(category != null && category.status != null
                && category.status == CATEGORY_ENABLED, ResultCode.PARAM_ERROR);
        if (demandType == DEMAND_COURSE) {
            BizException.isTrue(courseId != null, ResultCode.PARAM_ERROR);
        }
        if (courseId != null) {
            BizException.isTrue(courseId > 0, ResultCode.PARAM_ERROR);
            var course = courses.findById(courseId);
            BizException.isTrue(course != null && course.status != null
                    && course.status == COURSE_ENABLED, ResultCode.PARAM_ERROR);
        }
        BizException.isTrue(deadline != null, ResultCode.PARAM_ERROR);
        BizException.isTrue(deadline.isAfter(now), ResultCode.DEMAND_EXPIRED);
        validateBudget(budgetMin, budgetMax);

        var row = new Demand();
        row.demandType = demandType;
        row.courseId = courseId;
        row.categoryId = categoryId;
        row.title = title;
        row.specKey = specKey;
        row.budgetMin = budgetMin;
        row.budgetMax = budgetMax;
        row.campus = campus;
        row.deadline = deadline;
        row.accessoryHint = optional(rawAccessoryHint);
        row.description = optional(rawDescription);
        return row;
    }

    private static void validateBudget(BigDecimal budgetMin, BigDecimal budgetMax) {
        if (budgetMin != null) {
            BizException.isTrue(budgetMin.signum() >= 0
                    && budgetMin.stripTrailingZeros().scale() <= 2
                    && budgetMin.compareTo(MAX_BUDGET) <= 0, ResultCode.INVALID_AMOUNT);
        }
        if (budgetMax != null) {
            BizException.isTrue(budgetMax.signum() >= 0
                    && budgetMax.stripTrailingZeros().scale() <= 2
                    && budgetMax.compareTo(MAX_BUDGET) <= 0, ResultCode.INVALID_AMOUNT);
        }
        if (budgetMin != null && budgetMax != null) {
            BizException.isTrue(budgetMax.compareTo(budgetMin) >= 0, ResultCode.INVALID_AMOUNT);
        }
    }

    private boolean compatible(Item item, Demand demand) {
        if (!Objects.equals(item.categoryId, demand.categoryId)) {
            return false;
        }
        if (demand.courseId != null && !Objects.equals(item.courseId, demand.courseId)) {
            return false;
        }
        if (demand.specKey == null || item.specKey == null
                || !demandMatches.sameSpecification(demand.id, item.id)) {
            return false;
        }
        if (!Objects.equals(item.campus, demand.campus)) {
            return false;
        }
        if (item.price != null) {
            if (demand.budgetMin != null && item.price.compareTo(demand.budgetMin) < 0) {
                return false;
            }
            if (demand.budgetMax != null && item.price.compareTo(demand.budgetMax) > 0) {
                return false;
            }
        }
        return true;
    }

    private static String matchReason(Item item, Demand demand, String rawNote) {
        String reason = "同分类、同规格、同校区匹配";
        if (demand.courseId != null && demand.courseId.equals(item.courseId)) {
            reason = reason + "、同课程";
        }
        if (rawNote != null && !rawNote.isBlank()) {
            reason = reason + "；备注：" + rawNote;
        }
        return reason.length() <= 255 ? reason : reason.substring(0, 255);
    }

    private DemandSummary summary(Integer demandId) {
        DemandSummary summary = demands.findSummary(demandId);
        BizException.isTrue(summary != null, ResultCode.SYSTEM_ERROR);
        return summary;
    }

    private MatchView matchView(Integer matchId) {
        MatchView view = demandMatches.findViewById(matchId);
        BizException.isTrue(view != null, ResultCode.SYSTEM_ERROR);
        return view;
    }

    private static String optional(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.strip();
        return normalized.isEmpty() ? null : normalized;
    }

    private static void addHotCacheKeys(Collection<String> keys, String campus, Integer categoryId) {
        if (campus == null) {
            return;
        }
        keys.add(RedisKeys.hotDemand(campus, 0));
        if (categoryId != null) {
            keys.add(RedisKeys.hotDemand(campus, categoryId));
        }
    }

    static void invalidateAfterCommit(CacheService cache, Demand row) {
        var keys = new java.util.ArrayList<String>();
        addHotCacheKeys(keys, row.campus, row.categoryId);
        evictHotAfterCommit(cache, keys);
    }

    private static void evictHotAfterCommit(CacheService cache, Collection<String> keys) {
        List<String> snapshot = List.copyOf(keys);
        if (snapshot.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String key : snapshot) {
                        cache.del(key);
                    }
                }
            });
        } else {
            for (String key : snapshot) {
                cache.del(key);
            }
        }
    }
}
