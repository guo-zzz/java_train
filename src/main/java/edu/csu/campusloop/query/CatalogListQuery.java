package edu.csu.campusloop.query;

/** F12 课程与社团目录的维护查询：关键字匹配名称或编码，状态可选。 */
public class CatalogListQuery {
    private String keyword;
    private Integer status;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
