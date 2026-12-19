package edu.csu.campusloop.vo;

import java.util.List;

public record SwapCandidate(
    Integer groupId,
    String groupNo,
    Integer status,
    Integer confirmedCount,
    ItemSummary giveItem,
    ItemSummary receiveItem,
    List<String> memberAliases,
    String reason
) {
}
