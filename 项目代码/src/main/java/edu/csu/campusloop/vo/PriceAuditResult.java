package edu.csu.campusloop.vo;

/** API-120 成功响应：只说明该成交是否被排除出市场价参考统计，不改动真实成交金额与状态。 */
public record PriceAuditResult(Integer orderId, Boolean excluded) {
}
