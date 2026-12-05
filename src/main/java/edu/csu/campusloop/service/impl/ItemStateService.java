package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.CreditLog;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.CreditLogMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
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

    private static final int LIVE_LIMIT = 10;
    private final ItemMapper items;
    private final UserMapper users;
    private final OwnershipGuard ownership;
    private final CreditLogMapper credit;
    private final SysDictMapper dictionary;
    private final JsonUtil json;

    public ItemStateService(ItemMapper items, UserMapper users, OwnershipGuard ownership, CreditLogMapper credit,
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
        var row = lockedRow(itemId);
        BizException.isTrue(row.status == PENDING.code() && unreserved(row), ResultCode.INVALID_STATE);
        Statuses.Item next = pass ? LIVE : REJECTED;
        if (pass) {
            var publisher = users.findPublisherForUpdate(row.ownerId);
            BizException.isTrue(publisher != null && publisher.status == Statuses.User.ENABLED.code()
                    && Role.STUDENT.code().equals(publisher.role)
                    && Statuses.Verify.permitsStudentActivity(publisher.verifyStatus), ResultCode.FORBIDDEN);
            BizException.isTrue(hasLiveSpace(row.ownerId), ResultCode.ITEM_LIMIT);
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
            // Approval and release share the publisher lock so a returning item cannot exceed the live cap.
            owners.forEach(users::findPublisherForUpdate);
        }
        for (var row : rows) {
            Statuses.Item target = next == LIVE && !hasLiveSpace(row.ownerId) ? OFF_SHELF : next;
            BizException.isTrue(items.resolveReservation(row.id, source.code(), referenceId, target.code()) == 1,
                    ResultCode.INVALID_STATE);
        }
    }

    private void awardFirstApproval(Item row) {
        if (credit.hasPublishCredit(row.ownerId, row.id)) {
            return;
        }
        var rule = dictionary.findEnabled("credit_rule", "publish");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        var entry = new CreditLog();
        entry.userId = row.ownerId;
        entry.bizType = "publish";
        entry.bizId = row.id;
        entry.ruleCode = "publish";
        entry.delta = delta.intValue();
        entry.reason = "物品首次审核通过";
        entry.eventKey = "credit:publish:item:" + row.id;
        BizException.isTrue(users.addCredit(row.ownerId, entry.delta) == 1, ResultCode.SYSTEM_ERROR);
        entry.balanceAfter = users.creditBalance(row.ownerId);
        BizException.isTrue(credit.insert(entry) == 1, ResultCode.SYSTEM_ERROR);
    }

    private boolean hasLiveSpace(Integer ownerId) {
        return items.liveIdsForShare(ownerId, LIVE_LIMIT).size() < LIVE_LIMIT;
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
