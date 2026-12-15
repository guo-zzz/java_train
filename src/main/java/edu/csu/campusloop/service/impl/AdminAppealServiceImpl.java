package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.AppealAuditDto;
import edu.csu.campusloop.service.AdminAppealService;
import edu.csu.campusloop.vo.AppealView;
import org.springframework.stereotype.Service;

/**
 * API-078 接口骨架：路径、角色与参数校验就位，业务实现留待成员 2 的申诉提交与冲正服务接入。
 * 接入时应在此完成：待审状态校验（非法迁移 2005）、成立时新增反向流水并回填 reversal_log_id、
 * 通知申诉人，并保证复核与冲正同事务提交。
 */
@Service
public class AdminAppealServiceImpl implements AdminAppealService {
    @Override
    public Result<AppealView> audit(AppealAuditDto input) {
        BizException.isTrue(input != null, ResultCode.PARAM_ERROR);
        throw new BizException(ResultCode.DEPENDENCY_DOWN, "积分申诉复核服务待成员2接入，暂不可用");
    }
}
