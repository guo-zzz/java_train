package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ActivityJoin;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ActivityJoinMapper {
    ActivityJoin findById(@Param("id") Integer id);
    int insert(ActivityJoin row);

    /** 按唯一键 (activity_id,user_id) 读取，包含已取消或逻辑删除的行，供复用恢复。 */
    ActivityJoin findByActivityAndUser(@Param("activityId") Integer activityId, @Param("userId") Integer userId);

    /** 复用已取消（或曾被逻辑删除）的同一行恢复有效，保留 joinId。 */
    int reactivate(@Param("id") Integer id, @Param("itemId") Integer itemId);

    /** 有效报名数，应与 activity.joined_count 保持一致。 */
    long countActiveByActivityId(@Param("activityId") Integer activityId);

    /** 活动详情：有效报名关联的物品，按报名先后排序。 */
    List<Integer> findActiveItemIds(@Param("activityId") Integer activityId);

    /** 批量统计参与人数与真实成交的关联物品数（无有效报名的活动不返回行）。 */
    List<ActivityJoinCountRow> countSummaryByActivityIds(@Param("activityIds") List<Integer> activityIds);
}
