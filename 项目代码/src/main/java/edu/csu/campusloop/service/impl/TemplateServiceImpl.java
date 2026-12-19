package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.TemplateIdDto;
import edu.csu.campusloop.dto.TemplateSaveDto;
import edu.csu.campusloop.entity.ItemTemplate;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.ItemTemplateMapper;
import edu.csu.campusloop.query.TemplateListQuery;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.TemplateView;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class TemplateServiceImpl implements TemplateService {
    private final ItemTemplateMapper templates;
    private final CategoryMapper categories;
    private final CourseMapper courses;
    private final OperLogService logs;
    private final OwnershipGuard ownership;

    public TemplateServiceImpl(ItemTemplateMapper templates, CategoryMapper categories, CourseMapper courses,
                               OperLogService logs, OwnershipGuard ownership) {
        this.templates = templates;
        this.categories = categories;
        this.courses = courses;
        this.logs = logs;
        this.ownership = ownership;
    }

    @Override
    public Result<TemplateView> detail(TemplateIdDto input) {
        var found = templates.findById(input.templateId());
        BizException.isTrue(found != null && found.status == Statuses.Template.ENABLED.code(), ResultCode.NOT_FOUND);
        return Result.ok(view(found));
    }

    @Override
    public Result<Page<TemplateView>> list(TemplateListQuery query) {
        int size = PageUtils.pageSize(query);
        long offset = PageUtils.offset(query);
        Integer category = query.getCategoryId();
        Integer course = query.getCourseId();
        return Result.ok(PageUtils.load(templates.countEnabled(category, course), query,
                () -> templates.findEnabled(category, course, offset, size).stream()
                        .map(TemplateServiceImpl::view).toList()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<TemplateView> save(TemplateSaveDto input) {
        ownership.requireAdmin();
        boolean creating = input.templateId() == null;
        // 更新时先确认模板存在，否则引用了不存在的分类会把 2005 误报成 1006。
        var current = creating ? null : templates.findForUpdate(input.templateId());
        BizException.isTrue(creating || current != null, ResultCode.INVALID_STATE);
        // 模板挂在分类与课程上，先确认引用存在，避免外键异常变成 3001。
        BizException.isTrue(categories.findById(input.categoryId()) != null, ResultCode.NOT_FOUND);
        BizException.isTrue(input.courseId() == null || courses.findById(input.courseId()) != null,
                ResultCode.NOT_FOUND);
        var row = new ItemTemplate();
        row.name = input.name().strip();
        row.categoryId = input.categoryId();
        row.courseId = input.courseId();
        row.title = input.title().strip();
        row.specKey = input.specKey().strip();
        row.accessoryHint = input.accessoryHint() == null || input.accessoryHint().isBlank()
                ? null : input.accessoryHint().strip();
        // checked_at 记本次维护时间，列表按它倒序。
        row.checkedAt = TimeUtil.now();
        if (creating) {
            row.status = input.status() == null ? Statuses.Template.ENABLED.code() : input.status();
            BizException.isTrue(templates.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        } else {
            row.id = current.id;
            row.status = input.status() == null ? current.status : input.status();
            BizException.isTrue(templates.update(row) == 1, ResultCode.INVALID_STATE);
        }
        write(creating ? "template.create" : "template.update", row.id,
                "name=" + row.name + ", category=" + row.categoryId + ", status=" + row.status);
        return Result.ok(view(row));
    }

    private void write(String operation, Integer templateId, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "template";
        log.bizId = templateId;
        log.summary = detail.length() <= 1000 ? detail : detail.substring(0, 997) + "...";
        log.resultCode = ResultCode.SUCCESS.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank() ? UUID.randomUUID().toString()
                : (requestId.length() <= 64 ? requestId : requestId.substring(0, 64));
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static TemplateView view(ItemTemplate template) {
        return new TemplateView(template.id, template.name, template.title, template.categoryId, template.courseId,
                template.specKey, template.accessoryHint, template.checkedAt, template.status);
    }
}
