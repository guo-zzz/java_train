package edu.csu.campusloop.vo;

public record InvitationView(
    Integer invitationId,
    Integer offerSkillId,
    Integer targetSkillId,
    String peerAlias,
    Integer status,
    boolean fromFinished,
    boolean toFinished
) {
}
