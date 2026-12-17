package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.*;
import edu.csu.campusloop.util.*;
import edu.csu.campusloop.vo.ItemSummary;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import static edu.csu.campusloop.common.BizException.isTrue;
import static edu.csu.campusloop.common.ResultCode.*;

@Component
public class TradeSupport {
    private final UserMapper users;
    private final ItemMapper items;
    private final ExchangeOrderMapper orders;
    private final SysDictMapper dicts;
    private final JsonUtil json;
    private final NotifyOutboxService outbox;

    public TradeSupport(UserMapper users, ItemMapper items, ExchangeOrderMapper orders,
                        SysDictMapper dicts, JsonUtil json, NotifyOutboxService outbox) {
        this.users = users;
        this.items = items;
        this.orders = orders;
        this.dicts = dicts;
        this.json = json;
        this.outbox = outbox;
    }

    String alias(Integer id) {
        var u = users.findById(id);
        return u == null || u.publicAlias == null ? "校园用户" : u.publicAlias;
    }

    ItemSummary summary(Integer id) {
        var i = id == null ? null : items.findById(id);
        return i == null ? null : new ItemSummary(i.id, i.title, null, i.conditionLevel, i.tradeMode,
                i.price, i.expectItem, i.campus, i.status, i.createdAt);
    }

    static String number() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    static boolean validSlot(LocalDateTime at, LocalDateTime now) {
        return at.isAfter(now) && at.getHour() >= 9 && at.getHour() * 60 + at.getMinute() <= 1260
                && at.getMinute() % 30 == 0 && at.getSecond() == 0 && at.getNano() == 0;
    }

    void checkSlot(Collection<Integer> participants, LocalDateTime at, String place, String campus,
                   int orderId, int groupId) {
        var point = dicts.findEnabled("place", place);
        isTrue(validSlot(at, TimeUtil.now()) && point != null && campus != null &&
                campus.equals(json.parse(point.valueJson, JsonNode.class).path("campus").asString()), APPOINTMENT_CONFLICT);
        // 两种预约共用一组用户锁，避免同时查空后各自写入。
        var ids = new TreeSet<>(participants);
        ids.forEach(users::findPublisherForUpdate);
        for (int uid : ids) {
            isTrue(!orders.busy(uid, at, orderId, groupId), APPOINTMENT_CONFLICT);
        }
    }

    int delta(String rule) {
        var row = dicts.findEnabled("credit_rule", rule);
        isTrue(row != null && row.valueJson != null, SYSTEM_ERROR);
        var value = json.parse(row.valueJson, JsonNode.class).path("delta");
        isTrue(value.isInt(), SYSTEM_ERROR);
        return value.intValue();
    }

    void notice(String kind, int id, int uid, String event, String text) {
        outbox.enqueue(kind + ":" + event + ":" + id + ":" + uid, uid, "review".equals(kind) || "appeal".equals(kind) ? "credit" : kind, kind, id,
                new NotifyOutboxService.Payload(text, text + "，请查看详情。"));
    }
}
