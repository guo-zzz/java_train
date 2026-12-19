package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.NotifyReadAllDto;
import edu.csu.campusloop.dto.NotifyIdDto;
import edu.csu.campusloop.query.NotifyQuery;
import edu.csu.campusloop.service.NotificationService;
import edu.csu.campusloop.vo.NotifyView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notify")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/list")
    public Result<Page<NotifyView>> list(NotifyQuery query) {
        return service.list(query);
    }

    @PostMapping("/read")
    public Result<Boolean> read(@Valid @RequestBody NotifyIdDto input) {
        return service.read(input);
    }

    @PostMapping("/readAll")
    public Result<Integer> readAll(@Valid @RequestBody(required = false) NotifyReadAllDto input) {
        return service.readAll(input == null ? new NotifyReadAllDto(null) : input);
    }

    @GetMapping("/unreadCount")
    public Result<Integer> unreadCount() {
        return service.unreadCount();
    }
}
