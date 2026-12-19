package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.entity.CreditLog;
import edu.csu.campusloop.mapper.CreditLogMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.CreditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreditServiceImpl implements CreditService {
    private final CreditLogMapper credit;
    private final UserMapper users;

    public CreditServiceImpl(CreditLogMapper credit, UserMapper users) {
        this.credit = credit;
        this.users = users;
    }

    /**
     * 先按 event_key 判重（快路径），未记过才更新余额并落流水。
     * 并发下两个事务可能同时通过判重，此时 uk_credit_event 唯一索引会让后到者插入失败，
     * 整个业务事务回滚，物品状态一并回退，重试时走判重快路径，因此不会重复记分。
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void apply(CreditEvent event) {
        BizException.isTrue(event != null && event.eventKey() != null && !event.eventKey().isBlank()
                && event.userId() != null && event.ruleCode() != null && event.delta() != null
                && event.bizType() != null && event.bizId() != null, ResultCode.SYSTEM_ERROR);
        if (credit.findByEventKey(event.eventKey()) != null) {
            return;
        }
        BizException.isTrue(users.addCredit(event.userId(), event.delta()) == 1, ResultCode.SYSTEM_ERROR);
        Integer balance = users.creditBalance(event.userId());
        BizException.isTrue(balance != null, ResultCode.SYSTEM_ERROR);
        var entry = new CreditLog();
        entry.userId = event.userId();
        entry.bizType = event.bizType();
        entry.bizId = event.bizId();
        entry.ruleCode = event.ruleCode();
        entry.delta = event.delta();
        entry.balanceAfter = balance;
        entry.reason = event.reason() == null || event.reason().isBlank() ? event.ruleCode() : event.reason();
        entry.eventKey = event.eventKey();
        BizException.isTrue(credit.insert(entry) == 1, ResultCode.SYSTEM_ERROR);
    }
}
