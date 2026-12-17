package edu.csu.campusloop.vo;

public record SkillSummary(
    Integer skillId,
    String name,
    Integer skillType,
    String proficiency,
    String description,
    Integer status,
    String publisherAlias,
    boolean mine
) {
}
