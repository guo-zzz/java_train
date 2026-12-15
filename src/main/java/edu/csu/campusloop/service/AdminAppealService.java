package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.AppealAuditDto;
import edu.csu.campusloop.vo.AppealView;

/** API-078 积分申诉复核。业务实现（冲正流水与通知）由成员 2 的申诉服务接入。 */
public interface AdminAppealService {
    Result<AppealView> audit(AppealAuditDto input);
}
