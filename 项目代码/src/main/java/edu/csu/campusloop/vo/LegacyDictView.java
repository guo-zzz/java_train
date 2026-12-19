package edu.csu.campusloop.vo;

import tools.jackson.databind.JsonNode;

public record LegacyDictView(
    String dictCode,
    String label,
    JsonNode valueJson,
    Integer status,
    Integer sortNo
) {
}
