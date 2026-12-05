package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Report;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportMapper {
    Report findById(@Param("id") Integer id);
    int insert(Report row);

    /** 认领与处置前锁行：两个管理员同时推进同一条举报时，以这一行的状态为准。 */
    Report findByIdForUpdate(@Param("id") Integer id);

    long countByStatus(@Param("status") Integer status);

    List<Report> findPage(@Param("status") Integer status, @Param("offset") long offset, @Param("limit") int limit);

    /** 条件更新：仅待处理且无人认领时可认领，并发认领由数据库裁决只有一次成功。 */
    int claim(@Param("id") Integer id, @Param("handlerId") Integer handlerId);

    /** 条件更新：仅本人认领且仍处于核查中时可处置。 */
    int handle(@Param("id") Integer id, @Param("handlerId") Integer handlerId, @Param("status") int status,
               @Param("action") String action, @Param("result") String result);
}
