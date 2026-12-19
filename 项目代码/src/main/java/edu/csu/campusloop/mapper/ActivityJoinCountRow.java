package edu.csu.campusloop.mapper;

/**
 * 活动成果统计聚合行：participantCount 为有效报名人数（activity_join.status=1），
 * completeCount 为这些有效报名关联物品中经真实流转复核已完成的物品数。
 */
public class ActivityJoinCountRow {
    public Integer activityId;
    public Long participantCount;
    public Long completeCount;
}
