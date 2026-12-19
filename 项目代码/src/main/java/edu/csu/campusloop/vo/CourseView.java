package edu.csu.campusloop.vo;

public record CourseView(
    Integer courseId,
    String courseCode,
    String name,
    String major,
    String campus,
    String specHint,
    Integer status
) {
}
