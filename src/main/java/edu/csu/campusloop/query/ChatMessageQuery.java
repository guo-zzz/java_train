package edu.csu.campusloop.query;

public record ChatMessageQuery(
    Integer sessionId,
    Integer afterMessageId,
    Integer pageSize
) {
}
