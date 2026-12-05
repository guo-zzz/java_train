package edu.csu.campusloop.vo;

public record LoginView(
    Integer userId,
    String userName,
    String role,
    String campus,
    Integer creditScore,
    String redirect
) {
}
