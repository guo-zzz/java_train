package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.UserStatusDto;
import edu.csu.campusloop.dto.VerifyAuditDto;
import edu.csu.campusloop.query.AdminUserQuery;
import edu.csu.campusloop.vo.AdminUserView;
import edu.csu.campusloop.vo.UserStatusView;
import edu.csu.campusloop.vo.VerifyStatusView;

/** F12 账号侧处置：人工认证复核（API-065）与账号启停（API-066）。 */
public interface AccountAdminService {

    /** 复核清单与账号检索共用的分页列表；手机号与邮箱在输出前脱敏。 */
    Result<Page<AdminUserView>> list(AdminUserQuery query);

    Result<VerifyStatusView> auditVerification(VerifyAuditDto input);

    Result<UserStatusView> updateStatus(UserStatusDto input);
}
