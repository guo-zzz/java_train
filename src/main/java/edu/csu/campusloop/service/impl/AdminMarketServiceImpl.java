package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.service.MarketAdminService;
import edu.csu.campusloop.vo.PriceAuditResult;
import org.springframework.stereotype.Service;

/**
 * API-120 接口骨架：参数校验与权限已就位，业务实现待成员 4 的市场价统计服务接入。
 * 接入时应在此完成：锁定已完成寄售成交、按需写入 price_excluded 与 price_exclude_reason、
 * 失效对应规格的市场价缓存并写入关键审计，不修改真实成交金额与完成状态。
 */
@Service
public class AdminMarketServiceImpl implements MarketAdminService {
    @Override
    public Result<PriceAuditResult> exclude(MarketExcludeDto input) {
        BizException.isTrue(input != null && input.orderId() != null && input.orderId() > 0
                && input.reason() != null && !input.reason().isBlank(), ResultCode.PARAM_ERROR);
        throw new BizException(ResultCode.DEPENDENCY_DOWN, "异常成交排除与市场价统计服务待成员4接入，暂不可用");
    }
}
