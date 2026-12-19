package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public abstract class BaseEntity {
    public Integer id;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;
    public Integer isDeleted;
}
