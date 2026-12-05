package edu.csu.campusloop.query;

import jakarta.validation.constraints.Positive;

/** API-032 分类树入参：parentId 为空返回整棵树，非空返回该节点的子树。 */
public record CategoryQuery(@Positive Integer parentId) {
}
