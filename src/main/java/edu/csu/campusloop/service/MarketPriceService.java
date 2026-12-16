package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.query.MarketQuery;
import edu.csu.campusloop.vo.MarketPriceView;

public interface MarketPriceService {
    /** E08 / API-116：公开的同规格近 180 天有效寄售成交市场价参考。 */
    Result<MarketPriceView> price(MarketQuery query);

    /** F12 / API-120：管理员标记异常成交并返回排除后按目标物品规格重算的市场价。 */
    Result<MarketPriceView> exclude(MarketExcludeDto input);
}
