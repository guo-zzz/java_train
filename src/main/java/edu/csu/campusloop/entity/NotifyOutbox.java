package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class NotifyOutbox extends BaseEntity {
    public String eventKey;
    public Integer userId;
    public String notifyType;
    public String bizType;
    public Integer bizId;
    public String payloadJson;
    public Integer status;
    public Integer retryCount;
    public LocalDateTime nextRetryAt;
    public String lastError;
}
