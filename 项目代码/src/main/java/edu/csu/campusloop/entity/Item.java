package edu.csu.campusloop.entity;

import java.math.BigDecimal;

public class Item extends BaseEntity {
    public Integer ownerId;
    public Integer categoryId;
    public Integer courseId;
    public Integer templateId;
    public String title;
    public String specKey;
    public String conditionLevel;
    public String tradeMode;
    public String expectItem;
    public BigDecimal price;
    public String campus;
    public String tradePlace;
    public String description;
    public Integer status;
    public String lockType;
    public Integer lockRefId;
    public Integer viewCount;
    public String auditRemark;
}
