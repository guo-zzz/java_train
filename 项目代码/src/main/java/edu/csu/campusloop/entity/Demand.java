package edu.csu.campusloop.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Demand extends BaseEntity {
    public Integer userId;
    public Integer demandType;
    public Integer courseId;
    public Integer categoryId;
    public String title;
    public String specKey;
    public BigDecimal budgetMin;
    public BigDecimal budgetMax;
    public String campus;
    public LocalDateTime deadline;
    public String accessoryHint;
    public String description;
    public Integer status;
    public LocalDateTime firstResponseAt;
    public String auditRemark;
}
