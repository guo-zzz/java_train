package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.OrderVerifyDto;
import edu.csu.campusloop.service.OrderVerificationService;
import edu.csu.campusloop.vo.VerifyView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderVerificationController {
    private final OrderVerificationService verification;

    public OrderVerificationController(OrderVerificationService verification) {
        this.verification = verification;
    }

    @PostMapping("/api/order/verify")
    public Result<VerifyView> verify(@Valid @RequestBody OrderVerifyDto input) {
        return verification.verify(input);
    }
}
