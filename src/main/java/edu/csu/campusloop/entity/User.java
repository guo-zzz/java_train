package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class User extends BaseEntity {
    public String username;
    public String publicAlias;
    public String passwordHash;
    public String email;
    public String studentNo;
    public String realName;
    public String role;
    public String campus;
    public Integer clubId;
    public String phone;
    public String avatarPath;
    public Integer creditScore;
    public Integer verifyStatus;
    public Integer status;
    public Integer failedCount;
    public LocalDateTime lockedUntil;
}
