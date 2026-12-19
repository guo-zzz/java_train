package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class ChatSession extends BaseEntity {
    public String contextType;
    public Integer contextId;
    public Integer userLowId;
    public Integer userHighId;
    public Integer status;
    public LocalDateTime lastMessageAt;
}
