package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.Donation;
import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.mapper.ActivityMapper;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.DemandMatchMapper;
import edu.csu.campusloop.mapper.DepartureItemMapper;
import edu.csu.campusloop.mapper.DepartureListMapper;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.StatDailyMapper;
import edu.csu.campusloop.mapper.UserMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduledBusinessService {
    private final ExchangeOrderMapper orders;
    private final ActivityMapper activities;
    private final edu.csu.campusloop.common.CacheService cache;
    private final OrderEffects orderEffects;
    private final DemandMapper demands;
    private final DemandMatchMapper matches;
    private final DepartureListMapper lists;
    private final DepartureItemMapper details;
    private final DonationMapper donations;
    private final ClubMapper clubs;
    private final ClubScopePolicy scopePolicy;
    private final ItemMapper items;
    private final ItemStateService itemStates;
    private final StatDailyMapper statistics;
    private final UserMapper users;
    private final NotifyOutboxService outbox;

    public ScheduledBusinessService(ExchangeOrderMapper orders, ActivityMapper activities, OrderEffects orderEffects, DemandMapper demands,
                                    DemandMatchMapper matches, DepartureListMapper lists, DepartureItemMapper details,
                                    DonationMapper donations, ClubMapper clubs, ClubScopePolicy scopePolicy, ItemMapper items,
                                    ItemStateService itemStates,
                                    StatDailyMapper statistics, UserMapper users, NotifyOutboxService outbox,
                                    edu.csu.campusloop.common.CacheService cache) {
        this.cache = cache;
        this.orders = orders;
        this.activities = activities;
        this.orderEffects = orderEffects;
        this.demands = demands;
        this.matches = matches;
        this.lists = lists;
        this.details = details;
        this.donations = donations;
        this.clubs = clubs;
        this.scopePolicy = scopePolicy;
        this.items = items;
        this.itemStates = itemStates;
        this.statistics = statistics;
        this.users = users;
        this.outbox = outbox;
    }

    @Transactional(rollbackFor = Exception.class)
    public void closeOrder(Integer id, LocalDateTime now) {
        var order = orders.findForUpdate(id);
        if (order == null) {
            return;
        }
        if (orders.closeOverdue(id, order.orderStatus, OrderVerificationServiceImpl.TIMEOUT_CLOSE_REASON, now) == 1) {
            orderEffects.release(order);
            notifyParties(order, "order:timeout:", "流转超时已关闭", "本单已超时关闭，已解除物品占用。");
        } else if (order.orderStatus == Statuses.Order.HANDOVER.code() && order.appointmentAt != null &&
                !order.appointmentAt.plusHours(24).isAfter(now) &&
                ((order.fromVerifiedAt == null) != (order.toVerifiedAt == null))) {
            notifyParties(order, "order:partial-timeout:", "流转待人工核查", "本单仅一方核销，等待人工核查。");
            for (Integer admin : users.activeAdmins()) {
                enqueue("order:partial-review:" + order.id + ":" + admin, admin, "order", "order",
                        order.id, "有订单待核查", "有订单面交超时且仅一方核销，请人工核查。");
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void expireDemand(Integer id, LocalDateTime now) {
        if (demands.expire(id, now) == 1) {
            matches.invalidate(id, null);
            var demand = demands.findById(id);
            DemandServiceImpl.invalidateAfterCommit(cache, demand);
            enqueue("demand:expired:" + id, demand.userId, "demand", "demand", id,
                    "求物已到期", "该求物需求的有效期已结束。");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void remindDeparture(Integer id, LocalDateTime now) {
        var list = lists.findForUpdate(id);
        if (list == null || list.status != Statuses.Departure.OPEN.code()) {
            return;
        }
        long remaining = ChronoUnit.DAYS.between(now.toLocalDate(), list.deadline.toLocalDate());
        if (remaining == 1 || remaining == 3 || remaining == 7) {
            enqueue("departure:remind:" + id + ":" + remaining, list.userId, "departure", "departure", id,
                    "离校清单即将到期", "离清单交接期限还有 " + remaining + " 天。");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void processDepartureItem(Integer id, LocalDateTime now) {
        var candidate = details.findById(id);
        if (candidate == null) {
            return;
        }
        var list = lists.findForUpdate(candidate.listId);
        var detail = details.findForUpdate(id);
        if (list == null || list.status != Statuses.Departure.OPEN.code() || list.deadline.isAfter(now) ||
                detail == null || detail.status != Statuses.DepartureItem.PENDING.code() || !list.id.equals(detail.listId)) {
            return;
        }

        // 逐件授权优先使用明细上的接收社团；历史明细没有该列时回退到清单级社团。
        Integer clubId = detail.clubId != null ? detail.clubId : list.clubId;
        var club = clubId == null ? null : clubs.findForUpdate(clubId);
        var item = items.findForUpdate(detail.itemId);
        boolean available = item != null && list.userId.equals(item.ownerId) && item.status == Statuses.Item.LIVE.code()
                && item.lockType == null && item.id.equals(detail.activeItemId);
        if (detail.authorized != 1 || !available || club == null || club.status != Statuses.Club.RECEIVING.code() ||
                !scopePolicy.accepts(club, item.categoryId)) {
            boolean completed = item != null && item.status == Statuses.Item.COMPLETE.code();
            BizException.isTrue(details.resolve(id, completed ? Statuses.DepartureItem.TRADED.code() : Statuses.DepartureItem.INELIGIBLE.code(), false) == 1, ResultCode.INVALID_STATE);
            if (!completed && detail.authorized == 1) {
                enqueue("departure:ineligible:" + id, list.userId, "departure", "departure", list.id,
                        "离校物品待处理", "一件授权物品未通过到期条件，请查看离校清单。");
            }
            return;
        }

        var donation = new Donation();
        donation.itemId = item.id;
        donation.activeItemId = item.id;
        donation.donorId = list.userId;
        donation.clubId = club.id;
        donation.departureItemId = id;
        donation.purpose = "离校清单授权到期转捐";
        BizException.isTrue(donations.insert(donation) == 1, ResultCode.SYSTEM_ERROR);
        itemStates.reserve(item.id, list.userId, ItemStateService.LockSource.DONATION, donation.id);
        BizException.isTrue(details.resolve(id, Statuses.DepartureItem.DONATION_PENDING.code(), true) == 1, ResultCode.INVALID_STATE);
        enqueue("departure:donation:" + id + ":" + list.userId, list.userId, "departure", "donation", donation.id,
                "已生成待审快捐", "授权物品已生成待审申请，请等待接收社团审核。");
        for (Integer member : users.activeClubUsers(club.id)) {
            enqueue("departure:donation:" + id + ":" + member, member, "departure", "donation", donation.id,
                    "收到待审快捐", "有一件离校转捐申请等待社团审核。");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void finishDeparture(Integer id, LocalDateTime now) {
        lists.markDueHandled(id, now);
    }

    // INSERT ... SELECT 在 REPEATABLE READ 下会对来源表加共享锁，可能与用户写入互锁；
    // 日统计只读已提交事实，使用 READ COMMITTED 让 InnoDB 走一致性读，不阻塞业务事务。
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void aggregateDay(LocalDate day) {
        statistics.resetDay(day);
        statistics.aggregateDay(day);
    }

    /** 到期活动自动结束；报名 SQL 自身也校验 end_at，因此不会因任务延迟而多收报名。 */
    @Transactional(rollbackFor = Exception.class)
    public void finishExpiredActivities(LocalDateTime now, int limit) {
        activities.finishExpired(now, limit);
    }

    private void notifyParties(ExchangeOrder order, String eventPrefix, String title, String content) {
        for (Integer party : List.of(order.fromUserId, order.toUserId)) {
            enqueue(eventPrefix + order.id + ":" + party, party, "order", "order", order.id, title, content);
        }
    }

    private void enqueue(String key, Integer recipient, String type, String bizType, Integer bizId, String title, String content) {
        outbox.enqueue(key, recipient, type, bizType, bizId, new NotifyOutboxService.Payload(title, content));
    }
}
