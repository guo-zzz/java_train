package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReviewController {
    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/credit/log")
    public Result<Page<CreditLogView>> log(@Valid @ModelAttribute PageQuery q) {
        return service.log(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/review/submit")
    public Result<ReviewPublicView> submit(@Valid @RequestBody ReviewSubmitDto q) {
        return service.submit(q);
    }

    @GetMapping("/api/review/list")
    public Result<Page<ReviewPublicView>> list(@Valid @ModelAttribute ReviewQuery q) {
        return service.list(q);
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
