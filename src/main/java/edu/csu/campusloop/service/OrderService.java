package edu.csu.campusloop.service;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;

public interface OrderService {
    Result<OrderView> create(OrderCreateDto q);

    Result<OrderStatusView> confirm(OrderConfirmDto q);

    Result<OrderStatusView> cancel(OrderCancelDto q);

    Result<OrderStatusView> finish(OrderFinishDto q);

    Result<OrderStatusView> appoint(OrderAppointDto q);

    Result<Page<OrderSummary>> my(OrderMyQuery q);

    Result<OrderDetail> detail(OrderIdDto q);
}
