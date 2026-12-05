package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class IdempotencyRecord extends BaseEntity {
    public Integer userId;
    public String apiKey;
    public String requestKey;
    public String requestHash;
    public Integer status;
    public String responseJson;
    public LocalDateTime expiresAt;
}
