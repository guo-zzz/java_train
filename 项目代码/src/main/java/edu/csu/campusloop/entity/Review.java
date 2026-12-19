package edu.csu.campusloop.entity;

public class Review extends BaseEntity {
    public Integer orderId;
    public Integer swapGroupId;
    public Integer fromUserId;
    public Integer toUserId;
    public Integer rating;
    public String tagsJson;
    public String content;
}
