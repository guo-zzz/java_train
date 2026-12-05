package edu.csu.campusloop.entity;

public class CreditLog extends BaseEntity {
    public Integer userId;
    public String bizType;
    public Integer bizId;
    public String ruleCode;
    public Integer delta;
    public Integer balanceAfter;
    public String reason;
    public String eventKey;
}
