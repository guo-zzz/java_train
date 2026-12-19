package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.OrderVerifyDto;
import edu.csu.campusloop.vo.VerifyView;

public interface OrderVerificationService {
    Result<VerifyView> verify(OrderVerifyDto input);
}
