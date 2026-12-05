package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExportAuditService {
    @AuditLog(operation = "export.stats", bizType = "stat_daily")
    @Transactional(rollbackFor = Exception.class)
    public void statistics() {
        // The audit must commit before the export is generated.
    }

    @AuditLog(operation = "export.logs", bizType = "oper_log")
    @Transactional(rollbackFor = Exception.class)
    public void logs() {
        // Record the authorized access without including the filters or exported data.
    }

    @AuditLog(operation = "export.ledger", bizType = "donation")
    @Transactional(rollbackFor = Exception.class)
    public void ledger() {
        // Record the authorized access without including the exported records.
    }
}
