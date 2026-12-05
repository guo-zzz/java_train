package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.ItemTemplate;
import edu.csu.campusloop.mapper.ItemTemplateMapper;
import edu.csu.campusloop.dto.TemplateIdDto;
import edu.csu.campusloop.query.TemplateListQuery;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.vo.TemplateView;
import org.springframework.stereotype.Service;

@Service
public class TemplateServiceImpl implements TemplateService {
    private final ItemTemplateMapper templates;

    public TemplateServiceImpl(ItemTemplateMapper templates) {
        this.templates = templates;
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

    private static TemplateView view(ItemTemplate template) {
        return new TemplateView(template.id, template.name, template.title, template.categoryId, template.courseId,
                template.specKey, template.accessoryHint, template.checkedAt, template.status);
    }
}
