package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ActivityIdDto;
import edu.csu.campusloop.dto.ActivityJoinDto;
import edu.csu.campusloop.dto.ActivityPublishDto;
import edu.csu.campusloop.dto.ActivityUpdateDto;
import edu.csu.campusloop.entity.Activity;
import edu.csu.campusloop.entity.ActivityJoin;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.entity.SysDict;
import edu.csu.campusloop.mapper.ActivityJoinCountRow;
import edu.csu.campusloop.mapper.ActivityJoinMapper;
import edu.csu.campusloop.mapper.ActivityMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.ActivityQuery;
import edu.csu.campusloop.service.ActivityService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.ActivityDetail;
import edu.csu.campusloop.vo.ActivityJoinView;
import edu.csu.campusloop.vo.ActivitySummary;
import edu.csu.campusloop.vo.ItemSummary;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F15 换物集市与活动：发布、列表、报名、详情、编辑与结束（API-058/059/060/061/081/082）。
 *
 * <p>待确认项：DDD 的流程表提到“取消活动（0/1/2→4）”与“取消报名后释放名额”，但接口清单没有为
 * F15 定义任何取消报名 / 取消活动的 HTTP 入口，按约定不擅自新增路由。本实现只在内部按
 * activity_join.status=0 的已取消行支持“复用原行恢复有效（保留 joinId）”，待契约确认后再补入口。</p>
 */
@Service
public class ActivityServiceImpl implements ActivityService {
    private static final String CAMPUS_DICT = "campus";
    private static final String CONDITION_DICT = "condition";

    private final ActivityMapper activities;
    private final ActivityJoinMapper joins;
    private final ItemMapper items;
    private final ItemImageMapper images;
    private final SysDictMapper dictionary;
    private final OwnershipGuard ownership;

    public ActivityServiceImpl(ActivityMapper activities, ActivityJoinMapper joins, ItemMapper items,
                               ItemImageMapper images, SysDictMapper dictionary, OwnershipGuard ownership) {
        this.activities = activities;
        this.joins = joins;
        this.items = items;
        this.images = images;
        this.dictionary = dictionary;
        this.ownership = ownership;
    }

    /** API-058：管理员或社团发布活动，初始即为报名中（ENROLLING=1），joined_count=0。 */
    @Override
    @Idempotent(api = "API-058")
    @AuditLog(operation = "activity.publish", bizType = "activity")
    @Transactional(rollbackFor = Exception.class)
    public Result<ActivitySummary> publish(ActivityPublishDto input) {
        var user = publisher();
        String title = requiredText(input.title(), 100);
        String location = requiredText(input.location(), 100);
        String campus = requiredCampus(input.campus());
        BizException.isTrue(input.startAt() != null && input.endAt() != null
                && input.startAt().isBefore(input.endAt()), ResultCode.PARAM_ERROR);
        BizException.isTrue(input.quota() != null && input.quota() > 0, ResultCode.PARAM_ERROR);

        var row = new Activity();
        row.title = title;
        row.creatorId = user.userId();
        // 社团账号发布必须归属本社团；管理员发布的公共活动不归属任何社团。
        row.clubId = user.role() == Role.CLUB ? user.clubId() : null;
        row.campus = campus;
        row.location = location;
        row.startAt = input.startAt();
        row.endAt = input.endAt();
        row.quota = input.quota();
        row.joinedCount = 0;
        row.status = Statuses.Activity.ENROLLING.code();
        row.description = optionalDescription(input.description());
        BizException.isTrue(activities.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
        AuditContext.change(row.id, null, row.status, null);
        // 新发布的活动尚无报名，参与人数与成交数均为 0。
        return Result.ok(summaryOf(row, null));
    }

    /** API-059：公开活动分页。只返回活动本体与聚合统计，不返回任何报名者信息。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<ActivitySummary>> list(ActivityQuery query) {
        Integer status = query.getStatus();
        // 状态取值 0..4，越界直接判参数错误，避免静默返回空集。
        BizException.isTrue(status == null || status >= Statuses.Activity.DRAFT.code()
                && status <= Statuses.Activity.CANCELLED.code(), ResultCode.PARAM_ERROR);
        String campus = optionalCampus(query.getCampus());
        return Result.ok(PageUtils.load(activities.countList(campus, status), query,
                () -> summaries(activities.findList(campus, status, PageUtils.offset(query),
                        PageUtils.pageSize(query)))));
    }

    /**
     * API-060：已认证学生报名。
     *
     * <p>并发控制全部落在 MySQL：先在事务内 FOR UPDATE 锁活动行串行化同一活动的报名，再用
     * status=1 且 joined_count&lt;quota 且 end_at&gt;now 的条件更新原子加一，影响 0 行即未占到名额；
     * activity_join 的 uk_activity_user 唯一键兜底重复。全程不依赖 Redis，同一 (activity,user)
     * 的已取消行复用恢复且保留 joinId。</p>
     */
    @Override
    @Idempotent(api = "API-060")
    @Transactional(rollbackFor = Exception.class)
    public Result<ActivityJoinView> join(ActivityJoinDto input) {
        var user = ownership.requireVerifiedStudent();
        Integer activityId = input.activityId();
        Integer itemId = input.itemId();
        BizException.isTrue(activityId != null && activityId > 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(itemId == null || itemId > 0, ResultCode.PARAM_ERROR);
        LocalDateTime now = TimeUtil.now();

        // 事务内锁定活动行：同一活动的报名串行执行，避免最后名额被并发同时占到。
        Activity activity = activities.findForUpdate(activityId);
        BizException.isTrue(activity != null, ResultCode.NOT_FOUND);
        BizException.isTrue(activity.status != null && activity.status == Statuses.Activity.ENROLLING.code()
                && activity.endAt != null && activity.endAt.isAfter(now), ResultCode.INVALID_STATE);

        // 先识别既有有效报名（2015），不能为其再加名额。
        ActivityJoin existing = joins.findByActivityAndUser(activityId, user.userId());
        if (existing != null && Objects.equals(existing.status, Statuses.ActivityJoin.ACTIVE.code())
                && (existing.isDeleted == null || existing.isDeleted == 0)) {
            throw new BizException(ResultCode.DUPLICATE_JOIN);
        }

        // 携带的物品必须是本人当前可流转、未被任何业务占用且未删除的在售物品；报名本身不锁物。
        if (itemId != null) {
            requireJoinableItem(itemId, user.userId());
        }

        // 数据库条件更新裁决名额；不依赖任何缓存。
        int claimed = activities.claimSeat(activityId, now);
        if (claimed == 0) {
            // 影响 0 行时重读：确实已满返回 2014，其余（状态/时间变化）返回 2005。
            Activity fresh = activities.findById(activityId);
            boolean full = fresh != null && fresh.quota != null && fresh.joinedCount != null
                    && fresh.joinedCount >= fresh.quota;
            throw new BizException(full ? ResultCode.ACTIVITY_FULL : ResultCode.INVALID_STATE);
        }

        Integer joinId;
        try {
            if (existing != null) {
                // 已取消（或曾被逻辑删除）的同一行恢复有效，保留原 joinId，joined_count 只加这一次。
                BizException.isTrue(joins.reactivate(existing.id, itemId) == 1, ResultCode.DUPLICATE_JOIN);
                joinId = existing.id;
            } else {
                var row = new ActivityJoin();
                row.activityId = activityId;
                row.userId = user.userId();
                row.itemId = itemId;
                row.status = Statuses.ActivityJoin.ACTIVE.code();
                BizException.isTrue(joins.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
                joinId = row.id;
            }
        } catch (DuplicateKeyException duplicate) {
            // uk_activity_user 兜底：抛出业务异常让本事务（含已加的名额）完整回滚，再返回 2015。
            throw new BizException(ResultCode.DUPLICATE_JOIN);
        }

        Activity fresh = activities.findById(activityId);
        BizException.isTrue(fresh != null && fresh.quota != null && fresh.joinedCount != null,
                ResultCode.SYSTEM_ERROR);
        int remaining = Math.max(0, fresh.quota - fresh.joinedCount);
        return Result.ok(new ActivityJoinView(joinId, Statuses.ActivityJoin.ACTIVE.code(), remaining));
    }

    /** API-061：公开详情；items 仅来自有效报名关联物品，myJoinStatus 只查当前登录用户本人。 */
    @Override
    @Transactional(readOnly = true)
    public Result<ActivityDetail> detail(ActivityIdDto input) {
        Activity row = activities.findById(input.activityId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        List<ItemSummary> itemViews = itemSummaries(joins.findActiveItemIds(row.id));
        Integer myJoinStatus = null;
        var current = UserContext.current();
        if (current != null) {
            ActivityJoin mine = joins.findByActivityAndUser(row.id, current.userId());
            if (mine != null && (mine.isDeleted == null || mine.isDeleted == 0)) {
                myJoinStatus = mine.status;
            }
        }
        return Result.ok(new ActivityDetail(row.id, row.title, row.campus, row.location, row.startAt, row.endAt,
                row.quota, row.joinedCount, row.status, itemViews, myJoinStatus, row.description));
    }

    /** API-081：编辑未结束活动；合并后校验时间与名额，quota 不得小于有效报名人数。 */
    @Override
    @Idempotent(api = "API-081")
    @AuditLog(operation = "activity.update", bizType = "activity")
    @Transactional(rollbackFor = Exception.class)
    public Result<ActivitySummary> update(ActivityUpdateDto input) {
        var user = publisher();
        BizException.isTrue(hasUpdate(input), ResultCode.PARAM_ERROR);
        Activity current = activities.findForUpdate(input.activityId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        requireOwnerOrAdmin(current, user);
        // 只允许编辑草稿或报名中的活动；已进行中/已结束/已取消均不可编辑。
        BizException.isTrue(current.status != null && (current.status == Statuses.Activity.DRAFT.code()
                || current.status == Statuses.Activity.ENROLLING.code()), ResultCode.INVALID_STATE);

        // 未传字段保留原值；传入字段按空白/格式严格校验。
        String title = input.title() == null ? current.title : requiredText(input.title(), 100);
        String location = input.location() == null ? current.location : requiredText(input.location(), 100);
        LocalDateTime startAt = input.startAt() == null ? current.startAt : input.startAt();
        LocalDateTime endAt = input.endAt() == null ? current.endAt : input.endAt();
        Integer quota = input.quota() == null ? current.quota : input.quota();
        String description = input.description() == null ? current.description
                : optionalDescription(input.description());
        BizException.isTrue(startAt != null && endAt != null && startAt.isBefore(endAt), ResultCode.PARAM_ERROR);
        BizException.isTrue(quota != null && quota > 0, ResultCode.PARAM_ERROR);

        // joined_count 与有效报名数应同步；取二者较大值作为下限，避免任一偏差导致容量被缩到有效报名数以下。
        long activeJoins = joins.countActiveByActivityId(current.id);
        long occupied = Math.max(activeJoins, current.joinedCount == null ? 0L : current.joinedCount);
        BizException.isTrue(quota >= occupied, ResultCode.INVALID_STATE);

        var merged = new Activity();
        merged.id = current.id;
        merged.title = title;
        merged.location = location;
        merged.startAt = startAt;
        merged.endAt = endAt;
        merged.quota = quota;
        merged.description = description;
        // 行已加锁并完成全部校验；字段完全未变时 UPDATE 仍命中原行（不算失败）。
        BizException.isTrue(activities.updateBasic(merged) == 1, ResultCode.INVALID_STATE);

        current.title = title;
        current.location = location;
        current.startAt = startAt;
        current.endAt = endAt;
        current.quota = quota;
        current.description = description;
        AuditContext.change(current.id, current.status, current.status, null);
        return Result.ok(summaryOf(current));
    }

    /** API-082：结束未结束活动并置 FINISHED(3)；reason 只进审计摘要，不写 activity 表。 */
    @Override
    @Idempotent(api = "API-082")
    @AuditLog(operation = "activity.end", bizType = "activity")
    @Transactional(rollbackFor = Exception.class)
    public Result<ActivitySummary> end(ActivityIdDto input) {
        var user = publisher();
        Activity current = activities.findForUpdate(input.activityId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        requireOwnerOrAdmin(current, user);
        int before = current.status == null ? -1 : current.status;
        // 报名中/进行中/草稿等未结束未取消状态可结束；已结束或已取消返回 2005。
        BizException.isTrue(before == Statuses.Activity.DRAFT.code()
                || before == Statuses.Activity.ENROLLING.code()
                || before == Statuses.Activity.IN_PROGRESS.code(), ResultCode.INVALID_STATE);
        BizException.isTrue(activities.finish(current.id) == 1, ResultCode.INVALID_STATE);
        current.status = Statuses.Activity.FINISHED.code();
        String reason = input.reason() == null || input.reason().isBlank() ? null : input.reason().strip();
        AuditContext.change(current.id, before, current.status, null, reason);
        return Result.ok(summaryOf(current));
    }

    /** 管理员或社团账号；社团账号必须归属某个社团，否则无法管理活动归属。 */
    private UserContext.Principal publisher() {
        var user = UserContext.require();
        BizException.isTrue(user.role() == Role.ADMIN || user.role() == Role.CLUB, ResultCode.FORBIDDEN);
        if (user.role() == Role.CLUB) {
            BizException.isTrue(user.clubId() != null, ResultCode.FORBIDDEN);
        }
        return user;
    }

    /** ADMIN 可管理全部活动；CLUB 仅可管理 activity.club_id 与本账号 club_id 相同的活动。 */
    private static void requireOwnerOrAdmin(Activity activity, UserContext.Principal user) {
        if (user.role() == Role.ADMIN) {
            return;
        }
        boolean ownClub = user.role() == Role.CLUB && user.clubId() != null
                && user.clubId().equals(activity.clubId);
        BizException.isTrue(ownClub, ResultCode.FORBIDDEN);
    }

    /** 报名关联物品：本人所有、LIVE(1)、未被占用（lock_type/lock_ref_id 均为空）、未删除。 */
    private void requireJoinableItem(Integer itemId, Integer userId) {
        Item item = items.findById(itemId);
        BizException.isTrue(item != null && userId.equals(item.ownerId) && item.status != null
                && item.status == Statuses.Item.LIVE.code() && item.lockType == null && item.lockRefId == null,
                ResultCode.INVALID_STATE);
    }

    private static boolean hasUpdate(ActivityUpdateDto input) {
        return input.title() != null || input.location() != null || input.startAt() != null
                || input.endAt() != null || input.quota() != null || input.description() != null;
    }

    private String requiredCampus(String raw) {
        BizException.isTrue(raw != null && !raw.isBlank(), ResultCode.PARAM_ERROR);
        String code = raw.strip();
        BizException.isTrue(code.length() <= 32 && dictionary.findEnabled(CAMPUS_DICT, code) != null,
                ResultCode.PARAM_ERROR);
        return code;
    }

    private String optionalCampus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String code = raw.strip();
        BizException.isTrue(code.length() <= 32 && dictionary.findEnabled(CAMPUS_DICT, code) != null,
                ResultCode.PARAM_ERROR);
        return code;
    }

    private static String requiredText(String value, int maxLength) {
        BizException.isTrue(value != null && !value.isBlank(), ResultCode.PARAM_ERROR);
        String text = value.strip();
        BizException.isTrue(!text.isEmpty() && text.length() <= maxLength, ResultCode.PARAM_ERROR);
        return text;
    }

    private static String optionalDescription(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.strip();
        BizException.isTrue(text.length() <= 1000, ResultCode.PARAM_ERROR);
        return text;
    }

    private List<ActivitySummary> summaries(List<Activity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = rows.stream().map(row -> row.id).toList();
        Map<Integer, ActivityJoinCountRow> counts = new HashMap<>();
        for (ActivityJoinCountRow row : joins.countSummaryByActivityIds(ids)) {
            counts.put(row.activityId, row);
        }
        return rows.stream().map(row -> summaryOf(row, counts.get(row.id))).toList();
    }

    private ActivitySummary summaryOf(Activity row) {
        List<ActivityJoinCountRow> counts = joins.countSummaryByActivityIds(List.of(row.id));
        return summaryOf(row, counts.isEmpty() ? null : counts.get(0));
    }

    /**
     * participantCount：activity_join 中 status=1 且未删除的人数（通常与 joined_count 相同）。
     * completeCount：这些有效报名关联的 distinct item_id 中真实成交的物品数，由 SQL 复核。
     */
    private static ActivitySummary summaryOf(Activity row, ActivityJoinCountRow counts) {
        long participants = counts == null || counts.participantCount == null ? 0L : counts.participantCount;
        long completed = counts == null || counts.completeCount == null ? 0L : counts.completeCount;
        return new ActivitySummary(row.id, row.title, row.campus, row.location, row.startAt, row.endAt, row.quota,
                row.joinedCount, row.status, Math.toIntExact(participants), Math.toIntExact(completed));
    }

    /** 有效报名关联物品转成公开的 ItemSummary（不含发布者等敏感字段），按报名先后排序并去重。 */
    private List<ItemSummary> itemSummaries(List<Integer> rawItemIds) {
        List<Integer> itemIds = rawItemIds.stream().filter(Objects::nonNull).distinct().toList();
        if (itemIds.isEmpty()) {
            return List.of();
        }
        Map<Integer, Item> found = items.findByIds(itemIds).stream()
                .collect(Collectors.toMap(item -> item.id, Function.identity(), (first, second) -> first));
        Map<Integer, String> covers = images.findCovers(itemIds).stream()
                .collect(Collectors.toMap(image -> image.itemId, image -> image.filePath, (first, second) -> first));
        Map<String, String> labels = conditionLabels();
        List<ItemSummary> views = new ArrayList<>();
        for (Integer itemId : itemIds) {
            Item item = found.get(itemId);
            if (item == null) {
                continue;
            }
            views.add(new ItemSummary(item.id, item.title, covers.get(item.id), item.conditionLevel,
                    labels.getOrDefault(item.conditionLevel, item.conditionLevel), item.tradeMode, item.price,
                    item.expectItem, item.campus, item.status, item.createdAt));
        }
        return views;
    }

    /** 成色徽标文案：取全部成色字典（含停用项），保证历史物品仍能展示原成色。 */
    private Map<String, String> conditionLabels() {
        Map<String, String> labels = new HashMap<>();
        for (SysDict entry : dictionary.listByType(CONDITION_DICT)) {
            labels.put(entry.dictCode, entry.label == null || entry.label.isBlank() ? entry.dictCode : entry.label);
        }
        return labels;
    }
}
