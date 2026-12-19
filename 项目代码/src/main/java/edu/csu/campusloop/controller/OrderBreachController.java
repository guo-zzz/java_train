package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;
import edu.csu.campusloop.service.OrderBreachService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class OrderBreachController {
    private final OrderBreachService service;

    public OrderBreachController(OrderBreachService service) {
        this.service = service;
    }

    @RequireRole(Role.ADMIN)
    @PostMapping("/api/admin/order/breach")
    public Result<OrderStatusView> confirmBreach(@Valid @RequestBody BreachDto q) {
        return service.confirmBreach(q);
    }
}
