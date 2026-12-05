package edu.csu.campusloop.query;

public class ActivityQuery extends PageQuery {
    private String campus;
    private Integer status;

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
