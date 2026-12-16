package edu.csu.campusloop.query;

public class MatchQuery extends PageQuery {
    private Integer demandId;
    private String scope;

    public Integer getDemandId() {
        return demandId;
    }

    public void setDemandId(Integer demandId) {
        this.demandId = demandId;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }
}
