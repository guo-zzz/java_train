package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class SwapGroup extends BaseEntity {
    public String groupNo;
    public String campus;
    public Integer status;
    public LocalDateTime appointmentAt;
    public String tradePlace;
    public String verifyTokenHash;
    public LocalDateTime verifyExpiresAt;
    public LocalDateTime finishedAt;
    public String cancelReason;
}
