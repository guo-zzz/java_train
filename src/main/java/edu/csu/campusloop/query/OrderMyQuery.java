package edu.csu.campusloop.query;

public class OrderMyQuery extends PageQuery {
    private String role;
    private Integer orderStatus;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(Integer orderStatus) {
        this.orderStatus = orderStatus;
    }
}
