package edu.csu.campusloop.vo;

public record ClubPublicView(
    Integer id,
    String name,
    String campus,
    String acceptScope,
    Integer status
) {
}
