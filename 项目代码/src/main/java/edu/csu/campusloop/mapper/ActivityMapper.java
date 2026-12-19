package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Activity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ActivityMapper {
    Activity findById(@Param("id") Integer id);
    int insert(Activity row);

    /** 事务内锁定活动行，串行化同一活动的报名、编辑与结束。 */
    Activity findForUpdate(@Param("id") Integer id);

    /** 仅编辑未结束未取消的活动；字段由 Service 在行锁内合并后传入。 */
    int updateBasic(Activity row);

    /** 报名占名额：状态、余量与截止时间由数据库条件更新裁决。 */
    int claimSeat(@Param("id") Integer id, @Param("now") java.time.LocalDateTime now);

    /** 仅草稿/报名中/进行中的活动可结束为 FINISHED(3)。 */
    int finish(@Param("id") Integer id);

    /** 定时到期结束：只推进已经到达 end_at 的未结束活动，单批限量，可重复执行。 */
    int finishExpired(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);

    long countList(@Param("campus") String campus, @Param("status") Integer status);

    List<Activity> findList(@Param("campus") String campus, @Param("status") Integer status,
                            @Param("offset") long offset, @Param("limit") int limit);
}
