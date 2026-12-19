package edu.csu.campusloop.vo;

import java.util.List;

public record CategoryNode(
    Integer id,
    String name,
    Integer parentId,
    Integer sortNo,
    List<CategoryNode> children
) {
}
