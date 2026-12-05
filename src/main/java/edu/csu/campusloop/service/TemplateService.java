package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.TemplateIdDto;
import edu.csu.campusloop.dto.TemplateSaveDto;
import edu.csu.campusloop.query.TemplateListQuery;
import edu.csu.campusloop.vo.TemplateView;

public interface TemplateService {
    Result<TemplateView> detail(TemplateIdDto input);
    Result<Page<TemplateView>> list(TemplateListQuery query);

    /** API-115 模板维护：有 templateId 为更新，否则新建。 */
    Result<TemplateView> save(TemplateSaveDto input);
}
