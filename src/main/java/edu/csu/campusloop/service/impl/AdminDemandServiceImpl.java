package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.service.AdminDemandService;
import edu.csu.campusloop.vo.DemandAuditView;
import edu.csu.campusloop.vo.DemandView;
import org.springframework.stereotype.Service;

/**
 * API-093 / API-094 接口骨架：驳回原因校验已就位，待成员 3 的求物服务提供分页查询与状态推进后替换。
 * 接入时应在此完成：按 page/pageSize 分页返回待审求物（仅显示代号）；审核仅在待审状态推进，
 * 通过置为有效、驳回置为驳回并保存说明（驳回原因必填）；审核与审计同事务。
 */
@Service
public class AdminDemandServiceImpl implements AdminDemandService {
    @Override
    public Result<Page<DemandAuditView>> pending(PageQuery query) {
        throw new BizException(ResultCode.DEPENDENCY_DOWN, "求物审核列表服务待成员3接入，暂不可用");
    }

    @Override
    public Result<DemandView> audit(DemandAuditDto input) {
        BizException.isTrue(input != null, ResultCode.PARAM_ERROR);
        boolean pass = Boolean.TRUE.equals(input.pass());
        String remark = input.remark() == null ? null : input.remark().strip();
        // 只有驳回要求填写说明，通过时允许 remark 为空；与物品审核的驳回原因校验保持一致。
        BizException.isTrue(pass || (remark != null && !remark.isEmpty()), ResultCode.PARAM_ERROR);
        throw new BizException(ResultCode.DEPENDENCY_DOWN, "求物审核服务待成员3接入，暂不可用");
    }
}
