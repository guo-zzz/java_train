package edu.csu.campusloop.query;

/** F12 账号侧管理查询：按认证状态、账号状态与关键字筛选，供认证复核与启停共用。 */
public class AdminUserQuery extends PageQuery {
    private Integer verifyStatus;
    private Integer status;
    private String keyword;

    public Integer getVerifyStatus() {
        return verifyStatus;
    }

    public void setVerifyStatus(Integer verifyStatus) {
        this.verifyStatus = verifyStatus;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
