package edu.csu.campusloop.mapper;

/** 排除异常成交后重算市场价所用的订单目标物品规格。 */
public record MarketItemSpec(
    String specKey,
    Integer courseId,
    Integer categoryId
) {
}
