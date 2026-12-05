package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.NotifyReadAllDto;
import edu.csu.campusloop.dto.NotifyIdDto;
import edu.csu.campusloop.entity.Notify;
import edu.csu.campusloop.mapper.NotifyMapper;
import edu.csu.campusloop.query.NotifyQuery;
import edu.csu.campusloop.service.NotificationService;
import edu.csu.campusloop.vo.NotifyView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationServiceImpl implements NotificationService {
    private final NotifyMapper notifications;
    private final OwnershipGuard ownership;

    public NotificationServiceImpl(NotifyMapper notifications, OwnershipGuard ownership) {
        this.notifications = notifications;
        this.ownership = ownership;
    }

    @Override
    public Result<Page<NotifyView>> list(NotifyQuery query) {
        int userId = UserContext.require().userId();
        String type = query.getNotifyType();
        long count = notifications.countPage(userId, type);
        return Result.ok(PageUtils.load(count, query, () -> notifications
                .findPage(userId, type, PageUtils.offset(query), PageUtils.pageSize(query)).stream()
                .map(NotificationServiceImpl::view).toList()));
    }

    @Override
    @Idempotent(api = "API-037")
    @AuditLog(operation = "notify.read", bizType = "notify", critical = false)
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> read(NotifyIdDto input) {
        int userId = UserContext.require().userId();
        if (notifications.markRead(input.notifyId(), userId) == 1) {
            AuditContext.change(input.notifyId(), 0, 1, null);
            return Result.ok(true);
        }
        Notify current = notifications.findById(input.notifyId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        ownership.requireOwner(current.userId, "notify");
        BizException.isTrue(current.isRead == 1, ResultCode.INVALID_STATE);
        return Result.ok(true);
    }

    @Override
    @Idempotent(api = "API-038")
    @Transactional(rollbackFor = Exception.class)
    public Result<Integer> readAll(NotifyReadAllDto input) {
        int affected = notifications.markAllRead(UserContext.require().userId(), input.notifyType());
        return Result.ok(affected);
    }

    @Override
    public Result<Integer> unreadCount() {
        return Result.ok(notifications.countUnread(UserContext.require().userId()));
    }

    private static NotifyView view(Notify row) {
        return new NotifyView(row.id, row.notifyType, row.title, row.content, row.bizType, row.bizId,
                row.isRead == 1, row.createdAt);
    }
}
