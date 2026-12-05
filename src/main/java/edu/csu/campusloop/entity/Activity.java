package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class Activity extends BaseEntity {
    public String title;
    public Integer creatorId;
    public Integer clubId;
    public String campus;
    public String location;
    public LocalDateTime startAt;
    public LocalDateTime endAt;
    public Integer quota;
    public Integer joinedCount;
    public Integer status;
    public String description;
}
