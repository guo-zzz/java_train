package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * API-101 的逐件授权项。authorized/clubId 缺省时沿用请求顶层的默认值，
 * 以兼容旧的 itemIds[] + authorized + clubId 单值请求。
 */
public record DepartureItemSaveDto(
    @NotNull @Positive Integer itemId,
    Boolean authorized,
    @Positive Integer clubId
) {
}
