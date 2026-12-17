package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.DemandAuditView;
import edu.csu.campusloop.vo.DemandView;

/** API-093 待审求物与 API-094 求物内容审核。业务实现由成员 3 的求物服务接入。 */
public interface AdminDemandService {
    Result<Page<DemandAuditView>> pending(PageQuery query);

    Result<DemandView> audit(DemandAuditDto input);
}
