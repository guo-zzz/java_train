package edu.csu.campusloop.config;

import edu.csu.campusloop.common.IdempotencyService;
import edu.csu.campusloop.common.NotifyDispatcher;
import edu.csu.campusloop.common.SchedulerGate;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.SwapGroupMapper;
import edu.csu.campusloop.service.impl.SwapLifecycle;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.service.impl.CertificateFileGenerator;
import edu.csu.campusloop.mapper.DepartureItemMapper;
import edu.csu.campusloop.mapper.DepartureListMapper;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.service.impl.ScheduledBusinessService;
import edu.csu.campusloop.util.TimeUtil;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "campus-loop.jobs.enabled", havingValue = "true")
public class ScheduledJobs {
    private static final String ZONE = "Asia/Shanghai";
    private final SwapGroupMapper groups;
    private final SwapLifecycle swaps;
    private final JobSettings settings;
    private final SchedulerGate gate;
    private final NotifyDispatcher notifications;
    private final IdempotencyService idempotency;
    private final ExchangeOrderMapper orders;
    private final DemandMapper demands;
    private final DepartureListMapper lists;
    private final DepartureItemMapper details;
    private final ScheduledBusinessService business;
    private final edu.csu.campusloop.service.impl.DemandMatching matching;
    private final DonationMapper donations;
    private final CertificateFileGenerator certificates;

    public ScheduledJobs(SwapGroupMapper groups, SwapLifecycle swaps, JobSettings settings, SchedulerGate gate, NotifyDispatcher notifications,
                         IdempotencyService idempotency, ExchangeOrderMapper orders, DemandMapper demands,
                         DepartureListMapper lists, DepartureItemMapper details, ScheduledBusinessService business,
                         DonationMapper donations, CertificateFileGenerator certificates,
                         edu.csu.campusloop.service.impl.DemandMatching matching) {
        this.matching = matching;
        this.groups = groups;
        this.swaps = swaps;
        this.settings = settings;
        this.gate = gate;
        this.notifications = notifications;
        this.idempotency = idempotency;
        this.orders = orders;
        this.demands = demands;
        this.lists = lists;
        this.details = details;
        this.business = business;
        this.donations = donations;
        this.certificates = certificates;
    }

    @Scheduled(cron = "${campus-loop.jobs.notify-cron:*/30 * * * * *}", zone = ZONE)
    public void notifyDispatch() {
        gate.run("notify", () -> notifications.dispatchBatch(settings.limit()));
    }

    @Scheduled(cron = "${campus-loop.jobs.order-cron:0 * * * * *}", zone = ZONE)
    public void orderTimeout() {
        gate.run("order-timeout", () -> {
            var now = TimeUtil.now();
            gate.each("order-timeout", orders.dueIds(now, settings.limit()), id -> business.closeOrder(id, now));
            gate.each("swap-timeout", groups.dueIds(now, settings.limit()), id -> swaps.timeout(id, now));
        });
    }

    @Scheduled(cron = "${campus-loop.jobs.demand-cron:15 * * * * *}", zone = ZONE)
    public void demandExpiration() {
        gate.run("demand-expiry", () -> {
            var now = TimeUtil.now();
            gate.each("demand-expiry", demands.dueIds(now, settings.limit()), id -> business.expireDemand(id, now));
            matching.reconcile(settings.limit());
        });
    }

    @Scheduled(cron = "${campus-loop.jobs.departure-cron:30 0 * * * *}", zone = ZONE)
    public void departureDue() {
        gate.run("departure", () -> {
            var now = TimeUtil.now();
            gate.each("departure-reminders", lists.reminderIds(now, settings.limit()), id -> business.remindDeparture(id, now));
            gate.each("departure-items", details.dueIds(now, settings.limit()), id -> business.processDepartureItem(id, now));
            gate.each("departure-lists", lists.dueResolvedIds(now, settings.limit()), id -> business.finishDeparture(id, now));
        });
    }

    @Scheduled(cron = "${campus-loop.jobs.stats-cron:0 10 0 * * *}", zone = ZONE)
    public void dailyStatistics() {
        gate.run("daily-stats", () -> {
            var today = TimeUtil.now().toLocalDate();
            gate.each("daily-stats", List.of(today.minusDays(2), today.minusDays(1)), business::aggregateDay);
        });
    }

    @Scheduled(cron = "${campus-loop.jobs.activity-cron:0 * * * * *}", zone = ZONE)
    public void expireActivities() {
        gate.run("activity-expiry", () -> business.finishExpiredActivities(TimeUtil.now(), settings.limit()));
    }

    @Scheduled(cron = "${campus-loop.jobs.certificate-cron:45 * * * * *}", zone = ZONE)
    public void donationCertificates() {
        gate.run("donation-certificates", () ->
                gate.each("donation-certificates", donations.pendingCertificateIds(settings.limit()), certificates::generate));
    }

    @Scheduled(cron = "${campus-loop.jobs.idempotency-cron:0 30 0 * * *}", zone = ZONE)
    public void cleanupIdempotency() {
        gate.run("idempotency-cleanup", () -> idempotency.cleanupExpired(settings.limit()));
    }
}
