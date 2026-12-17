package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.service.MarketAdminService;
import edu.csu.campusloop.vo.PriceAuditResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-120 核查异常成交并调整参考统计（后台入口，接口骨架）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/market")
public class AdminMarketController {
    private final MarketAdminService market;

    public AdminMarketController(MarketAdminService market) {
        this.market = market;
    }

    @PostMapping("/exclude")
    public Result<PriceAuditResult> exclude(@Valid @RequestBody MarketExcludeDto input) {
        return market.exclude(input);
    }
}
