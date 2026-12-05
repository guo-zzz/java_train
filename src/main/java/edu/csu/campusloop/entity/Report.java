package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class Report extends BaseEntity {
    public Integer reporterId;
    public String targetType;
    public Integer targetId;
    public String reason;
    public String evidenceJson;
    public Integer status;
    public Integer handlerId;
    public String action;
    public String result;
    public LocalDateTime handledAt;
}
