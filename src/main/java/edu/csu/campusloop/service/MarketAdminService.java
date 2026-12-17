package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.vo.PriceAuditResult;

/** API-120 核查异常成交并调整参考统计。业务实现与市场价统计由成员 4 的服务接入。 */
public interface MarketAdminService {
    Result<PriceAuditResult> exclude(MarketExcludeDto input);
}
