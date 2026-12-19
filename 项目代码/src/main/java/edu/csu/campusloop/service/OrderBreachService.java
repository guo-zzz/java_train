package edu.csu.campusloop.service;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;

public interface OrderBreachService {
    Result<OrderStatusView> confirmBreach(BreachDto q);
}
