package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/order/create")
    public Result<OrderView> create(@Valid @RequestBody OrderCreateDto q) {
        return service.create(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/order/confirm")
    public Result<OrderStatusView> confirm(@Valid @RequestBody OrderConfirmDto q) {
        return service.confirm(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/order/cancel")
    public Result<OrderStatusView> cancel(@Valid @RequestBody OrderCancelDto q) {
        return service.cancel(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/order/finish")
    public Result<OrderStatusView> finish(@Valid @RequestBody OrderFinishDto q) {
        return service.finish(q);
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/api/order/appoint")
    public Result<OrderStatusView> appoint(@Valid @RequestBody OrderAppointDto q) {
        return service.appoint(q);
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/order/my")
    public Result<Page<OrderSummary>> my(@Valid @ModelAttribute OrderMyQuery q) {
        return service.my(q);
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/order/detail")
    public Result<OrderDetail> detail(@Valid @ModelAttribute OrderIdDto q) {
        return service.detail(q);
    }
}
