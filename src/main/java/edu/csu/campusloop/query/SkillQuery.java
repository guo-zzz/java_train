package edu.csu.campusloop.query;

public class SkillQuery extends PageQuery {
    private String scope;
    private Integer ownerId;

    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }
    public Integer getOwnerId() { return ownerId; }
    public void restrictTo(Integer owner) { ownerId = owner; }

    private Integer skillType;
    private String keyword;
    private String proficiency;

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

    public String getProficiency() {
        return proficiency;
    }

    public void setProficiency(String proficiency) {
        this.proficiency = proficiency;
    }
}
