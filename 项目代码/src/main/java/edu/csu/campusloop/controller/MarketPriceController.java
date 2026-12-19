package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.query.MarketQuery;
import edu.csu.campusloop.service.MarketPriceService;
import edu.csu.campusloop.vo.MarketPriceView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * E08 市场价参考（公开 GET，白名单 /api/market/price）与 F12 异常成交排除（仅管理员）。
 * 类上不加 @RequireRole，避免公开查询被管理员角色限制拦截。
 */
@RestController
public class MarketPriceController {
    private final MarketPriceService prices;

    public MarketPriceController(MarketPriceService prices) {
        this.prices = prices;
    }

    @GetMapping("/api/market/price")
    public Result<MarketPriceView> price(MarketQuery query) {
        return prices.price(query);
    }

    @PostMapping("/api/admin/market/exclude")
    @RequireRole(Role.ADMIN)
    public Result<MarketPriceView> exclude(@Valid @RequestBody MarketExcludeDto input) {
        return prices.exclude(input);
    }
}
