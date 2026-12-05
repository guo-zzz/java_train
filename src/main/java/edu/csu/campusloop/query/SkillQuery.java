package edu.csu.campusloop.query;

public class SkillQuery extends PageQuery {
    private Integer skillType;
    private String keyword;

    public Integer getSkillType() {
        return skillType;
    }

    public void setSkillType(Integer skillType) {
        this.skillType = skillType;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
