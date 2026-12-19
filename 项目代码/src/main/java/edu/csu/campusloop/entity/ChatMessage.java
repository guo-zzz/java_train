package edu.csu.campusloop.entity;

public class ChatMessage extends BaseEntity {
    public Integer sessionId;
    public Integer senderId;
    public String clientMessageId;
    public String content;
    public Integer status;
}
