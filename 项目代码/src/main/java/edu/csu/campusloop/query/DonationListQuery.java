package edu.csu.campusloop.query;

public class DonationListQuery extends PageQuery {
    private java.time.LocalDate from;
    private java.time.LocalDate to;

    public java.time.LocalDate getFrom() { return from; }
    public void setFrom(java.time.LocalDate from) { this.from = from; }
    public java.time.LocalDate getTo() { return to; }
    public void setTo(java.time.LocalDate to) { this.to = to; }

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
