package edu.csu.campusloop.vo;

public record SkillDetail(Integer skillId, String name, Integer skillType, String proficiency, String description,
                          Integer status, String publisherAlias, String complementHint) {
}
