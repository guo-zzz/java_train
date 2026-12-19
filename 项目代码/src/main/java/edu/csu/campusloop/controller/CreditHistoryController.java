package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.service.CreditHistoryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class CreditHistoryController {
    private final CreditHistoryService service;

    public CreditHistoryController(CreditHistoryService service) {
        this.service = service;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/credit/log")
    public Result<Page<CreditLogView>> log(@Valid @ModelAttribute PageQuery q) {
        return service.log(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/credit/appeal")
    public Result<AppealView> appeal(@Valid @RequestBody AppealSubmitDto q) {
        return service.appeal(q);
    }

    @RequireRole({Role.STUDENT,Role.ADMIN})
    @GetMapping("/api/credit/appeal/list")
    public Result<Page<AppealView>> appeals(@Valid @ModelAttribute AppealListQuery q) {
        return service.appeals(q);
    }
}
