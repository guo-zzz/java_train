package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.Notify;
import edu.csu.campusloop.entity.NotifyOutbox;
import edu.csu.campusloop.mapper.NotifyMapper;
import edu.csu.campusloop.mapper.NotifyOutboxMapper;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.util.TimeUtil;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NotifyDispatcher {
    private static final Logger LOG = LoggerFactory.getLogger(NotifyDispatcher.class);
    private static final int PENDING = Statuses.Outbox.PENDING.code();
    private static final int RETRY = Statuses.Outbox.RETRY.code();
    private static final int MANUAL = Statuses.Outbox.MANUAL.code();
    private static final List<Integer> RETRY_MINUTES = List.of(1, 5, 15);
    private final NotifyMapper notifications;
    private final NotifyOutboxMapper outbox;
    private final JsonUtil json;
    private final TransactionTemplate transaction;

    public NotifyDispatcher(NotifyMapper notifications, NotifyOutboxMapper outbox, JsonUtil json,
                            PlatformTransactionManager manager) {
        this.notifications = notifications;
        this.outbox = outbox;
        this.json = json;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public int dispatchBatch(int limit) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Outbox delivery runs after the business transaction");
        }
        var ids = outbox.dueIds(TimeUtil.now(), Math.min(Math.max(limit, 1), 500));
        int delivered = 0;
        for (Integer id : ids) {
            try {
                if (Boolean.TRUE.equals(transaction.execute(status -> deliver(id)))) {
                    delivered++;
                }
            } catch (RuntimeException failure) {
                LOG.warn("Notification event {} failed: {}", id, failure.getClass().getSimpleName());
                try {
                    transaction.executeWithoutResult(status -> retry(id));
                } catch (RuntimeException unavailable) {
                    LOG.warn("Notification event {} retry scheduling failed: {}", id, unavailable.getClass().getSimpleName());
                }
            }
        }
        return delivered;
    }

    private boolean deliver(Integer id) {
        var row = outbox.findForUpdate(id);
        if (!isDue(row, TimeUtil.now())) {
            return false;
        }
        var payload = json.parse(row.payloadJson, NotifyOutboxService.Payload.class);
        var notification = new Notify();
        notification.userId = row.userId;
        notification.eventKey = row.eventKey;
        notification.notifyType = row.notifyType;
        notification.bizType = row.bizType;
        notification.bizId = row.bizId;
        notification.title = payload.title();
        notification.content = payload.content();
        try {
            BizException.isTrue(notifications.insert(notification) == 1, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException alreadyDelivered) {
            // The same event was delivered by an earlier attempt.
        }
        BizException.isTrue(outbox.delivered(id, row.status) == 1, ResultCode.SYSTEM_ERROR);
        return true;
    }

    private void retry(Integer id) {
        var row = outbox.findForUpdate(id);
        var now = TimeUtil.now();
        if (!isDue(row, now)) {
            return;
        }
        int nextCount = row.retryCount + 1;
        boolean retry = nextCount <= RETRY_MINUTES.size();
        var nextAt = retry ? now.plusMinutes(RETRY_MINUTES.get(nextCount - 1)) : null;
        BizException.isTrue(outbox.reschedule(id, row.status, retry ? RETRY : MANUAL, nextCount,
                nextAt, "投递失败") == 1, ResultCode.SYSTEM_ERROR);
    }

    private boolean isDue(NotifyOutbox row, LocalDateTime now) {
        return row != null && (row.status == PENDING ||
                row.status == RETRY && row.nextRetryAt != null && !row.nextRetryAt.isAfter(now));
    }
}
