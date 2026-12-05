package edu.csu.campusloop.vo;

import java.util.List;

public record OrderView(
    Integer orderId,
    String orderNo,
    Integer orderStatus,
    List<Integer> lockedItems
) {
}
