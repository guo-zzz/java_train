package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record InvitationView(
    Integer invitationId,
    Integer offerSkillId,
    Integer targetSkillId,
    String peerAlias,
    Integer status,
    boolean fromFinished,
    boolean toFinished,
    String offerSkillName,
    String targetSkillName,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {
}
