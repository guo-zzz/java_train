package edu.csu.campusloop.mapper;

import java.time.LocalDateTime;

/** 评价公开列表的查询行：只含公开展示需要的字段，不携带账号、学号或联系方式。 */
public record ReviewListRow(
    Integer rating,
    String tagsJson,
    String content,
    String reviewerAlias,
    LocalDateTime createdAt
) {
}
