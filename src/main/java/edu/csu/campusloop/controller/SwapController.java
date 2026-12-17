package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.service.SwapService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class SwapController {
    private final SwapService service;

    public SwapController(SwapService service) {
        this.service = service;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/swap/candidates")
    public Result<List<SwapCandidate>> candidates(@Valid @ModelAttribute SwapCandidateQuery q) {
        return service.candidates(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/match")
    public Result<SwapView> match(@Valid @RequestBody SwapCandidateQuery q) {
        return service.match(q);
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/swap/detail")
    public Result<SwapView> detail(@Valid @ModelAttribute SwapArriveDto q) {
        return service.detail(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/confirm")
    public Result<SwapView> confirm(@Valid @RequestBody SwapConfirmDto q) {
        return service.confirm(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/cancel")
    public Result<SwapView> cancel(@Valid @RequestBody SwapCancelDto q) {
        return service.cancel(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/appoint")
    public Result<SwapView> appoint(@Valid @RequestBody SwapAppointDto q) {
        return service.appoint(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/arrive")
    public Result<SwapView> arrive(@Valid @RequestBody SwapArriveDto q) {
        return service.arrive(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/swap/verify")
    public Result<SwapView> verify(@Valid @RequestBody SwapVerifyDto q) {
        return service.verify(q);
    }
}
