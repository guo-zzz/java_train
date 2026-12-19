package edu.csu.campusloop.entity;

public class ChatMember extends BaseEntity {
    public Integer sessionId;
    public Integer userId;
    public String alias;
    public Integer lastReadMessageId;
}
