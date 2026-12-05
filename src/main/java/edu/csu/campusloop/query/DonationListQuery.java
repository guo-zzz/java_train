package edu.csu.campusloop.query;

public class DonationListQuery extends PageQuery {
    private Integer status;
    private String role;

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
