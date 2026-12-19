package edu.csu.campusloop.vo;

import java.util.List;

public record ChatMessages(
    List<ChatMessageView> list,
    Integer nextAfterMessageId,
    boolean hasMore
) {
    public ChatMessages {
        list = List.copyOf(list);
    }
}
