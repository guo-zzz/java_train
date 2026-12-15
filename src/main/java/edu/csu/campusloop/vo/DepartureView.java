package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

public record DepartureView(
    Integer listId,
    String name,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime deadline,
    Integer status,
    /** 清单指定的接收社团；编辑表单回填需要，摘要视图不必暴露。 */
    Integer clubId,
    Integer itemCount,
    Integer authorizedCount,
    List<DepartureItemView> items
) {
}
