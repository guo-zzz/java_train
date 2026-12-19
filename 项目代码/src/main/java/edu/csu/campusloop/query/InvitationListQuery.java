package edu.csu.campusloop.query;

public class InvitationListQuery extends PageQuery {
    private String role;
    private Integer status;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
