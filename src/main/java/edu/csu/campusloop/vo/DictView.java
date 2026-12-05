package edu.csu.campusloop.vo;

import tools.jackson.databind.JsonNode;

public record DictView(
    Integer id,
    String dictType,
    String dictCode,
    String label,
    JsonNode valueJson,
    Integer status,
    Integer sortNo
) {
}
