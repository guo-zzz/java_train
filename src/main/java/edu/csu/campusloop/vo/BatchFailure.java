package edu.csu.campusloop.vo;

public record BatchFailure(
    Integer id,
    Integer code,
    String msg
) {
}
