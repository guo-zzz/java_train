package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.UserStatusDto;
import edu.csu.campusloop.dto.VerifyAuditDto;
import edu.csu.campusloop.vo.UserStatusView;
import edu.csu.campusloop.vo.VerifyStatusView;

/** F12 账号侧处置：人工认证复核（API-065）与账号启停（API-066）。 */
public interface AccountAdminService {

    Result<VerifyStatusView> auditVerification(VerifyAuditDto input);

    Result<UserStatusView> updateStatus(UserStatusDto input);
}
