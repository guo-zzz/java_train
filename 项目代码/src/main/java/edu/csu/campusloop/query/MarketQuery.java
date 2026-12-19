package edu.csu.campusloop.query;

public record MarketQuery(
    Integer courseId,
    Integer categoryId,
    String specKey
) {
}
