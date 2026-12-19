package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class ItemTemplate extends BaseEntity {
    public String name;
    public Integer categoryId;
    public Integer courseId;
    public String title;
    public String specKey;
    public String accessoryHint;
    public Integer status;
    public LocalDateTime checkedAt;
}
