package edu.csu.campusloop.entity;

public class OperLog extends BaseEntity {
    public Integer operatorId;
    public String operatorRole;
    public String operation;
    public String bizType;
    public Integer bizId;
    public String requestId;
    public String ip;
    public Integer elapsedMs;
    public String summary;
    public Integer resultCode;
}
