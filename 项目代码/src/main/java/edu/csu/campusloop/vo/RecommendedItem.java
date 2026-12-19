package edu.csu.campusloop.vo;

public record RecommendedItem(
    Integer itemId,
    String title,
    String cover,
    String reason
) {
}
