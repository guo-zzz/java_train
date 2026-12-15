package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ClubSaveDto;
import edu.csu.campusloop.entity.Club;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.ClubMapper;
import edu.csu.campusloop.query.CatalogListQuery;
import edu.csu.campusloop.query.ClubQuery;
import edu.csu.campusloop.service.ClubService;
import edu.csu.campusloop.vo.AdminClubView;
import edu.csu.campusloop.vo.ClubPublicView;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class ClubServiceImpl implements ClubService {
    private final ClubMapper clubs;
    private final OperLogService logs;
    private final OwnershipGuard ownership;

    public ClubServiceImpl(ClubMapper clubs, OperLogService logs, OwnershipGuard ownership) {
        this.clubs = clubs;
        this.logs = logs;
        this.ownership = ownership;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<AdminClubView>> list(CatalogListQuery query) {
        ownership.requireAdmin();
        String keyword = query.getKeyword() == null ? "" : query.getKeyword().strip();
        Integer status = query.getStatus();
        BizException.isTrue(keyword.length() <= 32, ResultCode.PARAM_ERROR);
        BizException.isTrue(status == null || (status >= 0 && status <= 1), ResultCode.PARAM_ERROR);
        return Result.ok(clubs.findList(keyword, status).stream()
                .map(row -> new AdminClubView(row.id, row.name, row.campus, row.acceptScope,
                        row.contactHint, row.status))
                .toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ClubPublicView> save(ClubSaveDto input) {
        ownership.requireAdmin();
        String name = input.name().strip();
        String campus = input.campus().strip();
        var row = new Club();
        row.name = name;
        row.campus = campus;
        row.acceptScope = input.acceptScope().strip();
        row.contactHint = input.contactHint() == null || input.contactHint().isBlank()
                ? null : input.contactHint().strip();
        row.status = input.status() == null ? Statuses.Club.RECEIVING.code() : input.status();
        boolean creating = input.clubId() == null;
        if (creating) {
            // uk_club_name 是 (name, campus) 联合唯一，同名不同校区允许并存。
            BizException.isTrue(clubs.findByNameAndCampus(name, campus) == null, ResultCode.DUPLICATE);
            BizException.isTrue(clubs.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        } else {
            // 先确认社团存在，再判重名，避免把「不存在」误报成 1007。
            var current = clubs.findForUpdate(input.clubId());
            BizException.isTrue(current != null, ResultCode.NOT_FOUND);
            var sameName = clubs.findByNameAndCampus(name, campus);
            BizException.isTrue(sameName == null || sameName.id.equals(current.id), ResultCode.DUPLICATE);
            row.id = current.id;
            BizException.isTrue(clubs.update(row) == 1, ResultCode.NOT_FOUND);
        }
        write(creating ? "club.create" : "club.update", row.id,
                "name=" + name + ", campus=" + campus + ", status=" + row.status);
        return Result.ok(new ClubPublicView(row.id, row.name, row.campus, row.acceptScope, row.status));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<ClubPublicView>> list(ClubQuery query) {
        Integer status = query.status();
        // 契约（API-117）没有专有错误码，但状态只有 0/1；越界值直接判参数错误，避免静默返回空集。
        BizException.isTrue(status == null || status == Statuses.Club.PAUSED.code()
                || status == Statuses.Club.RECEIVING.code(), ResultCode.PARAM_ERROR);
        String campus = query.campus() == null || query.campus().isBlank() ? null : query.campus().strip();
        return Result.ok(clubs.listPublic(campus, status).stream()
                .map(row -> new ClubPublicView(row.id, row.name, row.campus, row.acceptScope, row.status))
                .toList());
    }

    private void write(String operation, Integer clubId, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "club";
        log.bizId = clubId;
        log.summary = clamp(detail, 1000);
        log.resultCode = ResultCode.SUCCESS.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank() ? UUID.randomUUID().toString() : clamp(requestId, 64);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
