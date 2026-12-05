package edu.csu.campusloop.service;

import edu.csu.campusloop.dto.CreditEvent;

/**
 * 全平台统一记账入口。调用方必须已处于业务事务中，本接口不负责开启事务。
 */
public interface CreditService {
    void apply(CreditEvent event);
}
