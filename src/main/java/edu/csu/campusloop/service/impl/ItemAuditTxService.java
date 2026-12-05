package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.vo.BatchFailure;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;

/**
 * 单件物品的审核事务。之所以单独成 bean，是因为批量审核要求「逐条独立事务」：
 * 若把本方法写在 ContentAuditServiceImpl 内部，@Transactional(REQUIRES_NEW) 会被自调用绕过，退化成整批一个事务。
 */
@Component
public class ItemAuditTxService {
    private static final int MAX_LIVE = 10;
    private static final int PENDING = Statuses.Item.PENDING.code();
    private static final int LIVE = Statuses.Item.LIVE.code();
    private static final int REJECTED = Statuses.Item.REJECTED.code();

    private final ItemMapper items;
    private final UserMapper users;
    private final CreditService credit;
    private final SysDictMapper dicts;
    private final JsonUtil json;
    private final OperLogService logs;
    private final NotifyOutboxService outbox;

    public ItemAuditTxService(ItemMapper items, UserMapper users, CreditService credit, SysDictMapper dicts,
                              JsonUtil json, OperLogService logs, NotifyOutboxService outbox) {
        this.items = items;
        this.users = users;
        this.credit = credit;
        this.dicts = dicts;
        this.json = json;
        this.logs = logs;
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public BatchFailure auditOne(Integer itemId, boolean pass, String remark) {
        Item snapshot = items.findById(itemId);
        if (snapshot == null) {
            return notFound(itemId);
        }
        // 先锁发布者 user 行，把同一发布者的并发审核串行化，再复查在售数量才有意义。
        if (users.findByIdForUpdate(snapshot.ownerId) == null) {
            return notFound(itemId);
        }
        Item locked = items.findForUpdate(itemId);
        if (locked == null) {
            return notFound(itemId);
        }
        if (locked.status == null || locked.status != PENDING) {
            audit(itemId, locked.status, locked.status, ResultCode.INVALID_STATE, "not pending");
            return new BatchFailure(itemId, ResultCode.INVALID_STATE.code(), "状态不允许：该物品不是待审状态");
        }
        if (pass) {
            return approve(locked);
        }
        return reject(locked, remark);
    }

    private BatchFailure approve(Item item) {
        // 当前读并锁定该发布者的在售物品行：可重复读隔离级别下普通 SELECT 会命中旧快照，
        // 并发审核时两件都会读到同样的旧数量，导致上限被突破。
        List<Integer> live = items.findLiveIdsForUpdate(item.ownerId);
        if (live.size() >= MAX_LIVE) {
            audit(item.id, PENDING, PENDING, ResultCode.ITEM_LIMIT, "live=" + live.size());
            return new BatchFailure(item.id, ResultCode.ITEM_LIMIT.code(), "在售物品已达上限（10 件）");
        }
        if (items.auditPass(item.id, PENDING) != 1) {
            audit(item.id, PENDING, PENDING, ResultCode.INVALID_STATE, "status changed");
            return new BatchFailure(item.id, ResultCode.INVALID_STATE.code(), "状态不允许：该物品不是待审状态");
        }
        reward(item);
        notifyOwner(item, LIVE, null);
        audit(item.id, PENDING, LIVE, null, null);
        return new BatchFailure(item.id, ResultCode.SUCCESS.code(), "审核通过");
    }

    private BatchFailure reject(Item item, String remark) {
        if (items.auditReject(item.id, PENDING, remark) != 1) {
            audit(item.id, PENDING, PENDING, ResultCode.INVALID_STATE, "status changed");
            return new BatchFailure(item.id, ResultCode.INVALID_STATE.code(), "状态不允许：该物品不是待审状态");
        }
        notifyOwner(item, REJECTED, remark);
        audit(item.id, PENDING, REJECTED, null, "remark=" + remark);
        return new BatchFailure(item.id, ResultCode.SUCCESS.code(), "已驳回");
    }

    /** 首次审核通过加发布分；驳回、回滚与再次上架都不加分，靠 event_key 判重兜底。 */
    private void reward(Item item) {
        var rule = dicts.findEnabled("credit_rule", "publish");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        credit.apply(new CreditEvent("credit:publish:item:" + item.id, item.ownerId, "publish",
                delta.intValue(), "publish", item.id, "首次发布审核通过"));
    }

    private void notifyOwner(Item item, int nextStatus, String remark) {
        String title = item.title == null || item.title.isBlank() ? "闲置物品" : item.title;
        String content = nextStatus == LIVE
                ? "你发布的「" + title + "」已通过审核，现已公开可流转。"
                : "你发布的「" + title + "」未通过审核，原因：" + remark + "。修改后可重新提交。";
        outbox.enqueue("item:audit:" + item.id + ":" + item.updatedAt, item.ownerId, "item", "item", item.id,
                new NotifyOutboxService.Payload(nextStatus == LIVE ? "审核通过" : "审核未通过", clamp(content, 500)));
    }

    private void audit(Integer itemId, Integer before, Integer after, ResultCode reason, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = "item.audit";
        log.bizType = "item";
        log.bizId = itemId;
        String summary = "before=" + before + ", after=" + after + ", reason=" + (reason == null ? 0 : reason.code());
        if (detail != null && !detail.isBlank()) {
            summary = summary + ", " + detail;
        }
        log.summary = clamp(summary, 1000);
        log.resultCode = reason == null ? ResultCode.SUCCESS.code() : reason.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank() ? UUID.randomUUID().toString() : clamp(requestId, 64);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static BatchFailure notFound(Integer itemId) {
        return new BatchFailure(itemId, ResultCode.NOT_FOUND.code(), "内容不存在或已下线");
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
