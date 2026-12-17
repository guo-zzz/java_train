package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.vo.ItemStatusView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import static edu.csu.campusloop.common.Statuses.Item.COMPLETE;
import static edu.csu.campusloop.common.Statuses.Item.LIVE;
import static edu.csu.campusloop.common.Statuses.Item.LOCKED;
import static edu.csu.campusloop.common.Statuses.Item.OFF_SHELF;
import static edu.csu.campusloop.common.Statuses.Item.PENDING;
import static edu.csu.campusloop.common.Statuses.Item.REJECTED;

@Service
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class ItemStateService {
    public enum LockSource {
        ORDER, DONATION, SWAP;

        private String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int OCCUPY_LIMIT = 10;
    private final ItemMapper items;
    private final UserMapper users;
    private final OwnershipGuard ownership;
    private final CreditService credit;
    private final SysDictMapper dictionary;
    private final JsonUtil json;

    public ItemStateService(ItemMapper items, UserMapper users, OwnershipGuard ownership, CreditService credit,
                            SysDictMapper dictionary, JsonUtil json) {
        this.items = items;
        this.users = users;
        this.ownership = ownership;
        this.credit = credit;
        this.dictionary = dictionary;
        this.json = json;
    }

    public Item owned(Integer id) {
        var row = lockedRow(id);
        ownership.requireOwner(row.ownerId, "item");
        return row;
    }

    public void resubmit(Item previous, Item submission) {
        requireEditable(previous);
        BizException.isTrue(items.updateSubmission(submission, previous.status) == 1, ResultCode.INVALID_STATE);
    }

    /**
     * 新发布一件物品：先锁发布者 user 行串行化同人的并发发布，再统计待审+在售+锁定的占用数。
     * 锁定读（FOR SHARE）保证并发事务能看到已提交的新增行。
     */
    public void requirePublishQuota(Integer ownerId) {
        users.findPublisherForUpdate(ownerId);
        BizException.isTrue(occupyingCount(ownerId) < OCCUPY_LIMIT, ResultCode.ITEM_LIMIT);
    }

    /**
     * 编辑重提：原件若已占用额度（待审、在售）不重复计数；下架、驳回件重提后变为待审，占用量加一。
     */
    public void requireResubmitQuota(Item previous) {
        users.findPublisherForUpdate(previous.ownerId);
        int extra = occupying(previous.status) ? 0 : 1;
        BizException.isTrue(occupyingCount(previous.ownerId) + extra <= OCCUPY_LIMIT, ResultCode.ITEM_LIMIT);
    }

    public void requireEditable(Item row) {
        BizException.isTrue(unreserved(row) && (row.status == PENDING.code() || row.status == LIVE.code()
                || row.status == OFF_SHELF.code() || row.status == REJECTED.code()), ResultCode.INVALID_STATE);
    }

    public void delete(Item row) {
        requireEditable(row);
        BizException.isTrue(!items.hasActiveTrade(row.id) &&
                items.softDelete(row.id, row.ownerId, row.status) == 1, ResultCode.INVALID_STATE);
    }

    public void offShelf(Item row, String reason) {
        move(row, LIVE, OFF_SHELF, optional(reason));
    }

    @AuditLog(operation = "item.audit", bizType = "item")
    @Transactional(rollbackFor = Exception.class)
    public Result<ItemStatusView> review(Integer itemId, boolean pass, String remark) {
        ownership.requireAdmin();
        String reason = optional(remark);
        BizException.isTrue((pass || reason != null) && (remark == null || remark.length() <= 255), ResultCode.PARAM_ERROR);
        // 与发布、重提统一先锁发布者。若先各自锁一件待审品，再扫描该用户全部物品，会形成循环等待。
        var candidate = items.findById(itemId);
        BizException.isTrue(candidate != null, ResultCode.NOT_FOUND);
        var publisher = pass ? users.findPublisherForUpdate(candidate.ownerId) : null;
        var row = lockedRow(itemId);
        BizException.isTrue(candidate.ownerId.equals(row.ownerId), ResultCode.INVALID_STATE);
        BizException.isTrue(row.status == PENDING.code() && unreserved(row), ResultCode.INVALID_STATE);
        Statuses.Item next = pass ? LIVE : REJECTED;
        if (pass) {
            BizException.isTrue(publisher != null && publisher.status == Statuses.User.ENABLED.code()
                    && Role.STUDENT.code().equals(publisher.role)
                    && Statuses.Verify.permitsStudentActivity(publisher.verifyStatus), ResultCode.FORBIDDEN);
            BizException.isTrue(publisher.creditScore != null && publisher.creditScore >= 60,
                    ResultCode.CREDIT_RESTRICTED);
            // 待审件本身已占一个额度：审核前复查占用总数未越过上限，超限则保持待审且不加分。
            BizException.isTrue(occupyingCount(row.ownerId) <= OCCUPY_LIMIT, ResultCode.ITEM_LIMIT);
            awardFirstApproval(row);
        }
        move(row, PENDING, next, reason);
        AuditContext.change(row.id, PENDING.code(), next.code(), null);
        return Result.ok(new ItemStatusView(row.id, next.code()));
    }

    public void reserve(Integer itemId, Integer ownerId, LockSource source, Integer referenceId) {
        BizException.isTrue(items.reserve(itemId, ownerId, source.code(), referenceId) == 1, ResultCode.ITEM_LOCKED);
    }

    public void resolve(Collection<Integer> itemIds, LockSource source, Integer referenceId, Statuses.Item next) {
        BizException.isTrue(next == LIVE || next == OFF_SHELF || next == COMPLETE, ResultCode.INVALID_STATE);
        var rows = new ArrayList<Item>();
        var owners = new TreeSet<Integer>();
        for (Integer id : new TreeSet<>(itemIds)) {
            var row = items.findForUpdate(id);
            BizException.isTrue(row != null && row.status == LOCKED.code() && source.code().equals(row.lockType)
                    && referenceId.equals(row.lockRefId), ResultCode.INVALID_STATE);
            rows.add(row);
            owners.add(row.ownerId);
        }
        if (next == LIVE) {
            // 额度按“待审+在售+锁定”总数计算，锁定件解回在售占用总数不变，不增加额度。
            owners.forEach(users::findPublisherForUpdate);
        }
        for (var row : rows) {
            BizException.isTrue(items.resolveReservation(row.id, source.code(), referenceId, next.code()) == 1,
                    ResultCode.INVALID_STATE);
        }
    }

    private void awardFirstApproval(Item row) {
        var rule = dictionary.findEnabled("credit_rule", "publish");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        // 全平台唯一记账入口：判重、余额、流水都由 CreditService 负责，事件键与 F06 约定一致。
        credit.apply(new CreditEvent("credit:publish:item:" + row.id, row.ownerId, "publish",
                delta.intValue(), "publish", row.id, "物品首次审核通过"));
    }

    private int occupyingCount(Integer ownerId) {
        // 多取一条用于判断“是否已达到或超过上限”，只作哨兵，不参与业务展示。
        return items.occupyingIdsForShare(ownerId, OCCUPY_LIMIT + 1).size();
    }

    private static boolean occupying(int status) {
        return status == PENDING.code() || status == LIVE.code() || status == LOCKED.code();
    }

    private Item lockedRow(Integer id) {
        var row = items.findForUpdate(id);
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        return row;
    }

    private void move(Item row, Statuses.Item from, Statuses.Item to, String remark) {
        BizException.isTrue(row.status == from.code() && unreserved(row) &&
                items.transitionUnreserved(row.id, from.code(), to.code(), remark) == 1, ResultCode.INVALID_STATE);
    }

    private static boolean unreserved(Item row) {
        return row.lockType == null && row.lockRefId == null;
    }

    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
