package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.TemplateSaveDto;
import edu.csu.campusloop.service.TemplateService;
import edu.csu.campusloop.vo.TemplateView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F12 发布模板维护：API-115。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/template")
public class AdminTemplateController {
    private final TemplateService templates;

    public AdminTemplateController(TemplateService templates) {
        this.templates = templates;
    }

    @PostMapping("/save")
    public Result<TemplateView> save(@Valid @RequestBody TemplateSaveDto input) {
        return templates.save(input);
    }
}
