package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class DepartureList extends BaseEntity {
    public Integer userId;
    public String name;
    public LocalDateTime deadline;
    public Integer clubId;
    public Integer status;
}
