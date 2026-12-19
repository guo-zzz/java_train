package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class SwapMember extends BaseEntity {
    public Integer groupId;
    public Integer userId;
    public Integer giveItemId;
    public Integer receiveItemId;
    public Integer confirmed;
    public Integer appointmentOk;
    public LocalDateTime arrivedAt;
    public LocalDateTime verifiedAt;
    public Integer activeItemId;
}
