package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class Donation extends BaseEntity {
    public Integer itemId;
    public Integer donorId;
    public Integer clubId;
    public Integer departureItemId;
    public String purpose;
    public Integer status;
    public Integer activeItemId;
    public Integer reviewerId;
    public String auditRemark;
    public Integer receivedBy;
    public LocalDateTime receivedAt;
    public String warehouseRef;
    public String certificateNo;
    public String certificateTokenHash;
    public Integer certificateStatus;
    public String certificatePath;
}
