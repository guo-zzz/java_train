package edu.csu.campusloop.dto;

/**
 * 统一记账事件。字段顺序与详细设计第四章 F06 方法表中 CreditService.apply 的入参一致。
 * eventKey 由调用方按业务事件生成，credit_log 的 uk_credit_event 唯一索引保证同一事件只记一次。
 */
public record CreditEvent(
    String eventKey,
    Integer userId,
    String ruleCode,
    Integer delta,
    String bizType,
    Integer bizId,
    String reason
) {
}
