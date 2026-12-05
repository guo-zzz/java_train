package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ItemAuditDto;
import edu.csu.campusloop.query.AuditQuery;
import edu.csu.campusloop.vo.BatchFailure;
import edu.csu.campusloop.vo.ItemAuditView;
import java.util.List;

public interface ContentAuditService {
    Result<Page<ItemAuditView>> itemPending(AuditQuery query);

    Result<List<BatchFailure>> itemAudit(ItemAuditDto input);
}
