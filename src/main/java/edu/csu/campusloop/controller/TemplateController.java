package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.TemplateIdDto;
import edu.csu.campusloop.query.TemplateListQuery;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.vo.TemplateView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/template")
public class TemplateController {
    private final TemplateService templates;

    public TemplateController(TemplateService templates) {
        this.templates = templates;
    }

    @GetMapping("/list")
    public Result<Page<TemplateView>> list(TemplateListQuery query) {
        return templates.list(query);
    }

    @GetMapping("/detail")
    @RequireRole(Role.STUDENT)
    public Result<TemplateView> detail(@Valid TemplateIdDto input) {
        return templates.detail(input);
    }
}
