package edu.csu.campusloop.entity;

import java.time.LocalDateTime;

public class SkillInvitation extends BaseEntity {
    public Integer fromUserId;
    public Integer toUserId;
    public Integer offerSkillId;
    public Integer targetSkillId;
    public Integer status;
    public Integer fromFinished;
    public Integer toFinished;
    public LocalDateTime finishedAt;
}
