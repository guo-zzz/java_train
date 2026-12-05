package edu.csu.campusloop.query;

public class ReviewQuery extends PageQuery {
    private Integer targetUserId;

    public Integer getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(Integer targetUserId) {
        this.targetUserId = targetUserId;
    }
}
