package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * F12 认证复核与账号启停使用的账号视图。
 * 复核需要核对真实姓名与学号，这两项按原值返回；手机号与邮箱按 F14 脱敏要求打码后再输出。
 */
public record AdminUserView(
    Integer userId,
    String username,
    String publicAlias,
    String realName,
    String studentNo,
    String email,
    String phone,
    String campus,
    Integer creditScore,
    Integer verifyStatus,
    Integer status,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
