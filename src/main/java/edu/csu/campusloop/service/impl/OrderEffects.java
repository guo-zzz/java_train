package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.util.JsonUtil;
import java.time.LocalDateTime;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Component
public class OrderEffects {
    private final edu.csu.campusloop.mapper.ItemMapper items;
    private final edu.csu.campusloop.common.CacheService cache;
    private final ItemStateService itemStates;
    private final DemandMapper demands;
    private final DemandMatchMapper matches;
    private final CreditService credit;
    private final SysDictMapper dicts;
    private final JsonUtil json;
    private final NotifyOutboxService outbox;

    public OrderEffects(ItemStateService itemStates, DemandMapper demands, DemandMatchMapper matches,
                        CreditService credit, SysDictMapper dicts,
                        JsonUtil json, NotifyOutboxService outbox,
                        edu.csu.campusloop.mapper.ItemMapper items, edu.csu.campusloop.common.CacheService cache) {
        this.items = items;
        this.cache = cache;
        this.itemStates = itemStates;
        this.demands = demands;
        this.matches = matches;
        this.credit = credit;
        this.dicts = dicts;
        this.json = json;
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void complete(ExchangeOrder order, LocalDateTime now) {
        updateItems(order, Statuses.Item.COMPLETE);
        if ("consign".equals(order.tradeMode)) {
            var item = items.findById(order.itemId);
            MarketPriceServiceImpl.invalidateAfterCommit(cache, item.specKey, item.courseId, item.categoryId);
        }
        if (order.demandId != null && demands.satisfy(order.demandId, now) == 1) {
            DemandServiceImpl.invalidateAfterCommit(cache, demands.findById(order.demandId));
            matches.satisfy(order.demandId, order.itemId);
            matches.invalidate(order.demandId, order.itemId);
        }
        var rule = dicts.findEnabled("credit_rule", "complete");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        int amount = delta.intValue();
        for (Integer party : new TreeSet<>(java.util.List.of(order.fromUserId, order.toUserId))) {
            credit.apply(new CreditEvent("order:" + order.id + ":" + party + ":complete", party,
                    "complete", amount, "finish", order.id, "完成流转"));
            outbox.enqueue("order:finish:" + order.id + ":" + party, party, "order", "order", order.id,
                    new NotifyOutboxService.Payload("流转已完成", "双方已核销，本次流转已完成。"));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void release(ExchangeOrder order) {
        updateItems(order, Statuses.Item.LIVE);
        if (order.demandId != null) {
            matches.releaseMatch(order.demandId, order.itemId);
        }
    }

    private void updateItems(ExchangeOrder order, Statuses.Item next) {
        var ids = order.offerItemId == null ? java.util.List.of(order.itemId)
                : java.util.List.of(order.itemId, order.offerItemId);
        itemStates.resolve(ids, ItemStateService.LockSource.ORDER, order.id, next);
    }
}
