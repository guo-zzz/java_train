package edu.csu.campusloop.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ExchangeOrder extends BaseEntity {
    public String orderNo;
    public Integer itemId;
    public Integer offerItemId;
    public Integer fromUserId;
    public Integer toUserId;
    public String tradeMode;
    public BigDecimal agreedPrice;
    public Integer orderStatus;
    public String message;
    public Integer demandId;
    public LocalDateTime appointmentAt;
    public String tradePlace;
    public Integer appointmentFromOk;
    public Integer appointmentToOk;
    public String verifyTokenHash;
    public LocalDateTime verifyExpiresAt;
    public LocalDateTime fromVerifiedAt;
    public LocalDateTime toVerifiedAt;
    public LocalDateTime finishedAt;
    public String closeReason;
    public Integer priceExcluded;
    public String priceExcludeReason;
}
