package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.DemandAuditView;

/** API-093 待审求物与 API-094 求物内容审核。 */
public interface AdminDemandService {
    Result<Page<DemandAuditView>> pending(PageQuery query);

    Result<DemandAuditView> audit(DemandAuditDto input);
}
