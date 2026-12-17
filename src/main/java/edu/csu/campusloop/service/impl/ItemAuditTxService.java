package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.vo.BatchFailure;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单件物品审核的事务边界。
 * 「逐条独立事务」是手册对 API-045 的硬要求：整批共用一个事务会让一条失败连累其余。
 * 状态推进交给 ItemStateService.review，避免与既有实现重复；本类只负责事务边界与结果通知。
 */
@Component
public class ItemAuditTxService {
    private static final int LIVE = Statuses.Item.LIVE.code();
    private static final int REJECTED = Statuses.Item.REJECTED.code();

    private final DemandMatching matching;
    private final ItemStateService states;
    private final ItemMapper items;
    private final NotifyOutboxService outbox;

    public ItemAuditTxService(ItemStateService states, ItemMapper items, NotifyOutboxService outbox, DemandMatching matching) {
        this.matching = matching;
        this.states = states;
        this.items = items;
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public BatchFailure auditOne(Integer itemId, boolean pass, String remark) {
        Item snapshot = items.findById(itemId);
        if (snapshot == null) {
            return new BatchFailure(itemId, ResultCode.NOT_FOUND.code(), ResultCode.NOT_FOUND.message());
        }
        // 业务失败由 review 抛 BizException：异常穿出本方法即回滚这一条，外层逐条捕获，不影响其余。
        states.review(itemId, pass, remark);
        if (pass) matching.onItem(itemId);
        int next = pass ? LIVE : REJECTED;
        notifyOwner(snapshot, next, remark);
        return new BatchFailure(itemId, ResultCode.SUCCESS.code(), pass ? "审核通过" : "已驳回");
    }

    private void notifyOwner(Item item, int nextStatus, String remark) {
        String title = item.title == null || item.title.isBlank() ? "闲置物品" : item.title;
        String content = nextStatus == LIVE
                ? "你发布的「" + title + "」已通过审核，现已公开可流转。"
                : "你发布的「" + title + "」未通过审核，原因：" + remark + "。修改后可重新提交。";
        outbox.enqueue("item:audit:" + item.id + ":" + item.updatedAt, item.ownerId, "item", "item", item.id,
                new NotifyOutboxService.Payload(nextStatus == LIVE ? "审核通过" : "审核未通过", clamp(content, 500)));
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
