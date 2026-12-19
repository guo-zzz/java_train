package edu.csu.campusloop.vo;

public record ProfileView(
    Integer userId,
    String userName,
    String publicAlias,
    String role,
    String campus,
    Integer creditScore,
    Integer verifyStatus,
    String avatarPath,
    String phone
) {
}
