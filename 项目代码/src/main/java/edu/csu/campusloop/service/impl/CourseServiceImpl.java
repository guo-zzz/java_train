package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.CourseSaveDto;
import edu.csu.campusloop.entity.Course;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.query.CatalogListQuery;
import edu.csu.campusloop.query.CourseQuery;
import edu.csu.campusloop.service.CourseService;
import edu.csu.campusloop.vo.CourseView;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class CourseServiceImpl implements CourseService {
    private final CourseMapper courses;
    private final OperLogService logs;
    private final OwnershipGuard ownership;

    public CourseServiceImpl(CourseMapper courses, OperLogService logs, OwnershipGuard ownership) {
        this.courses = courses;
        this.logs = logs;
        this.ownership = ownership;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<CourseView>> list(CatalogListQuery query) {
        ownership.requireAdmin();
        String keyword = query.getKeyword() == null ? "" : query.getKeyword().strip();
        Integer status = query.getStatus();
        BizException.isTrue(keyword.length() <= 32, ResultCode.PARAM_ERROR);
        BizException.isTrue(status == null || (status >= 0 && status <= 1), ResultCode.PARAM_ERROR);
        return Result.ok(courses.findList(keyword, status).stream()
                .map(row -> new CourseView(row.id, row.courseCode, row.name, row.major, row.campus,
                        row.specHint, row.status))
                .toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<CourseView> save(CourseSaveDto input) {
        ownership.requireAdmin();
        String code = input.courseCode().strip();
        var row = new Course();
        row.courseCode = code;
        row.name = input.name().strip();
        row.major = blankToNull(input.major());
        row.campus = input.campus().strip();
        row.specHint = blankToNull(input.specHint());
        boolean creating = input.courseId() == null;
        if (creating) {
            // uk_course_code 只认编码，新建时编码已被占用即 1007。
            BizException.isTrue(courses.findByCode(code) == null, ResultCode.DUPLICATE);
            row.status = Statuses.Course.ENABLED.code();
            BizException.isTrue(courses.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        } else {
            // 先确认被改的课程存在，否则改编码时会误报 1007；契约把「课程不存在」归到 2005。
            var current = courses.findForUpdate(input.courseId());
            BizException.isTrue(current != null, ResultCode.INVALID_STATE);
            var sameCode = courses.findByCode(code);
            BizException.isTrue(sameCode == null || sameCode.id.equals(current.id), ResultCode.DUPLICATE);
            row.id = current.id;
            row.status = current.status;
            BizException.isTrue(courses.update(row) == 1, ResultCode.INVALID_STATE);
        }
        write(creating ? "course.create" : "course.update", row.id, "code=" + code + ", campus=" + row.campus);
        return Result.ok(new CourseView(row.id, row.courseCode, row.name, row.major, row.campus, row.specHint,
                row.status));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<CourseView>> list(CourseQuery query) {
        String campus = query.campus() == null || query.campus().isBlank() ? null : query.campus().strip();
        String keyword = query.keyword() == null || query.keyword().isBlank() ? null : query.keyword().strip();
        return Result.ok(courses.listPublic(campus, keyword).stream()
                .map(row -> new CourseView(row.id, row.courseCode, row.name, row.major, row.campus, row.specHint,
                        row.status))
                .toList());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    private void write(String operation, Integer courseId, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "course";
        log.bizId = courseId;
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
