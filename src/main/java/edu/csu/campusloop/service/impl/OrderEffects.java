package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.CreditLog;
import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.mapper.CreditLogMapper;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.util.JsonUtil;
import java.time.LocalDateTime;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Component
public class OrderEffects {
    private final ItemStateService itemStates;
    private final DemandMapper demands;
    private final DemandMatchMapper matches;
    private final CreditLogMapper credit;
    private final UserMapper users;
    private final SysDictMapper dicts;
    private final JsonUtil json;
    private final NotifyOutboxService outbox;

    public OrderEffects(ItemStateService itemStates, DemandMapper demands, DemandMatchMapper matches,
                        CreditLogMapper credit, UserMapper users, SysDictMapper dicts,
                        JsonUtil json, NotifyOutboxService outbox) {
        this.itemStates = itemStates;
        this.demands = demands;
        this.matches = matches;
        this.credit = credit;
        this.users = users;
        this.dicts = dicts;
        this.json = json;
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void complete(ExchangeOrder order, LocalDateTime now) {
        updateItems(order, Statuses.Item.COMPLETE);
        if (order.demandId != null && demands.satisfy(order.demandId, now) == 1) {
            matches.satisfy(order.demandId, order.itemId);
            matches.invalidate(order.demandId, order.itemId);
        }
        var rule = dicts.findEnabled("credit_rule", "complete");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        int amount = delta.intValue();
        for (Integer party : new TreeSet<>(java.util.List.of(order.fromUserId, order.toUserId))) {
            BizException.isTrue(users.addCredit(party, amount) == 1, ResultCode.SYSTEM_ERROR);
            var entry = new CreditLog();
            entry.userId = party;
            entry.bizType = "finish";
            entry.bizId = order.id;
            entry.ruleCode = "complete";
            entry.delta = amount;
            entry.balanceAfter = users.creditBalance(party);
            entry.reason = "完成流转";
            entry.eventKey = "credit:finish:order:" + order.id + ":" + party;
            BizException.isTrue(credit.insert(entry) == 1, ResultCode.SYSTEM_ERROR);
            outbox.enqueue("order:finish:" + order.id + ":" + party, party, "order", "order", order.id,
                    new NotifyOutboxService.Payload("流转已完成", "双方已核销，本次流转已完成。"));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void release(ExchangeOrder order) {
        updateItems(order, Statuses.Item.LIVE);
    }

    private void updateItems(ExchangeOrder order, Statuses.Item next) {
        var ids = order.offerItemId == null ? java.util.List.of(order.itemId)
                : java.util.List.of(order.itemId, order.offerItemId);
        itemStates.resolve(ids, ItemStateService.LockSource.ORDER, order.id, next);
    }
}
