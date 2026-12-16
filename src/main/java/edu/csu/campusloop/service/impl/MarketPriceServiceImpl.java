package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.mapper.ExchangeOrderMapper;
import edu.csu.campusloop.mapper.MarketItemSpec;
import edu.csu.campusloop.mapper.MarketPriceAggregate;
import edu.csu.campusloop.mapper.MarketPriceMapper;
import edu.csu.campusloop.query.MarketQuery;
import edu.csu.campusloop.service.MarketPriceService;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.MarketPriceView;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class MarketPriceServiceImpl implements MarketPriceService {
    private static final int MIN_SAMPLES = 5;
    private static final int WINDOW_DAYS = 180;
    private static final int PRICE_SCALE = 2;
    private static final int SPEC_KEY_MAX_LENGTH = 120;
    private static final int REASON_MAX_LENGTH = 255;
    private static final String CONSIGN = "consign";
    private static final int EXCLUDED = 1;

    private final OwnershipGuard ownership;
    private final MarketPriceMapper prices;
    private final ExchangeOrderMapper orders;
    private final CacheService cache;

    public MarketPriceServiceImpl(OwnershipGuard ownership, MarketPriceMapper prices, ExchangeOrderMapper orders,
                                  CacheService cache) {
        this.ownership = ownership;
        this.prices = prices;
        this.orders = orders;
        this.cache = cache;
    }

    @Override
    public Result<MarketPriceView> price(MarketQuery query) {
        String specKey = query == null ? null : query.specKey();
        BizException.isTrue(specKey != null, ResultCode.PARAM_ERROR);
        // 与物品写入路径一致只去首尾空白；等值比较交给库表（utf8mb4_0900_ai_ci 大小写不敏感）。
        specKey = specKey.strip();
        BizException.isTrue(!specKey.isEmpty() && specKey.length() <= SPEC_KEY_MAX_LENGTH, ResultCode.PARAM_ERROR);
        Integer courseId = query.courseId();
        Integer categoryId = query.categoryId();
        BizException.isTrue(courseId == null || courseId > 0, ResultCode.PARAM_ERROR);
        BizException.isTrue(categoryId == null || categoryId > 0, ResultCode.PARAM_ERROR);

        LocalDateTime now = TimeUtil.now();
        String key = cacheKey(specKey, courseId, categoryId);
        MarketPriceView cached = cache.getJson(key, MarketPriceView.class);
        if (cached != null) {
            return Result.ok(cached);
        }
        MarketPriceView view = aggregate(specKey, courseId, categoryId, now);
        // 样本不足的视图也缓存；Redis 故障时 CacheService 静默降级，本次仍返回 MySQL 聚合结果。
        cache.setJson(key, view, RedisKeys.MARKET_TTL);
        return Result.ok(view);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @AuditLog(operation = "market.exclude", bizType = "exchange_order", critical = true)
    public Result<MarketPriceView> exclude(MarketExcludeDto input) {
        ownership.requireAdmin();
        BizException.isTrue(input != null && input.orderId() != null && input.orderId() > 0, ResultCode.PARAM_ERROR);
        String reason = input.reason() == null ? "" : input.reason().strip();
        BizException.isTrue(!reason.isEmpty() && reason.length() <= REASON_MAX_LENGTH, ResultCode.PARAM_ERROR);

        // 锁订单行，避免与核销/取消等状态变更并发；同一订单的排除请求串行。
        ExchangeOrder order = orders.findForUpdate(input.orderId());
        // API-120 只约定 1003/2005：订单不存在、非已完成寄售或成交金额不合法，一律按当前状态不可排除处理。
        BizException.isTrue(order != null, ResultCode.INVALID_STATE);
        BizException.isTrue(order.orderStatus != null && order.orderStatus == Statuses.Order.COMPLETE.code()
                && CONSIGN.equals(order.tradeMode)
                && order.agreedPrice != null && order.agreedPrice.signum() > 0, ResultCode.INVALID_STATE);

        MarketItemSpec item = prices.findItemSpec(order.itemId);
        BizException.isTrue(item != null && item.specKey() != null && !item.specKey().isBlank(),
                ResultCode.INVALID_STATE);
        String specKey = item.specKey().strip();

        boolean alreadyExcluded = order.priceExcluded != null && order.priceExcluded == EXCLUDED;
        if (!alreadyExcluded) {
            BizException.isTrue(prices.exclude(order.id, reason) == 1, ResultCode.INVALID_STATE);
        }
        // 幂等：已排除的订单不重复 UPDATE，也不覆盖首次留存的排除理由；仍进入同一事务审计。
        AuditContext.change(order.id, alreadyExcluded ? EXCLUDED : 0, EXCLUDED, null, reason);

        // 事务内只读数据库最新事实重算，不读缓存（排除已在本事务生效），也不做 Redis 远程调用。
        MarketPriceView fresh = aggregate(specKey, item.courseId(), item.categoryId(), TimeUtil.now());
        invalidateAfterCommit(specKey, item.courseId(), item.categoryId());
        return Result.ok(fresh);
    }

    /**
     * 聚合近 180 天（[now-180d, now]，含边界）同规格有效已完成寄售样本。
     * 有效样本为 exchange_order 与目标 item 均未删除、双方均为寄售、订单已完成、
     * agreed_price 非空且大于 0、price_excluded=0、finished_at 非空且落在窗口内。
     */
    private MarketPriceView aggregate(String specKey, Integer courseId, Integer categoryId, LocalDateTime now) {
        MarketPriceAggregate row = prices.aggregate(specKey, courseId, categoryId, now.minusDays(WINDOW_DAYS), now);
        int sampleSize = row == null || row.sampleSize() == null ? 0 : row.sampleSize();
        if (row == null || sampleSize < MIN_SAMPLES || row.mean() == null || row.min() == null || row.max() == null) {
            // 不足 5 笔（或没有任何有效数值）：保留真实样本数，价格与时间区间全部为 null，不造伪值。
            return new MarketPriceView(null, null, null, sampleSize, true, null, null);
        }
        return new MarketPriceView(money(row.mean()), money(row.min()), money(row.max()), sampleSize, false,
                row.startAt(), row.endAt());
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * market:price:{sha256} 缓存键。摘要原文由 courseId、strip 后的 specKey、categoryId 三部分
     * 以 "|" 固定分隔拼成：前后两段只可能是数字或空串，specKey 中即使含 "|" 也不会改变首尾分隔位置，
     * 因此不同参数组合不会碰撞；键中不出现用户原字符串。null 与任何正数编码不同，参数维度互相隔离。
     */
    static String cacheKey(String specKey, Integer courseId, Integer categoryId) {
        String canonical = (courseId == null ? "" : courseId.toString()) + "|" + cacheSpecKey(specKey) + "|"
                + (categoryId == null ? "" : categoryId.toString());
        return RedisKeys.marketPrice(HashUtil.sha256(canonical));
    }

    /**
     * 缓存键中的规格规范化：去首尾空白、全角 ASCII 转半角、统一小写。
     * 只用于缓存键摘要，不改变传给 SQL 的等值参数（物品写入路径也只做 strip，库表列为
     * utf8mb4_0900_ai_ci，大小写/全半角按同一规格匹配）；这样大小写或全半角不同的查询
     * 共享同一缓存键，异常成交失效时也会被同一组受影响键覆盖。
     */
    static String cacheSpecKey(String specKey) {
        String stripped = specKey.strip();
        StringBuilder folded = new StringBuilder(stripped.length());
        for (int i = 0; i < stripped.length(); i++) {
            char ch = stripped.charAt(i);
            if (ch >= '\uFF01' && ch <= '\uFF5E') {
                ch = (char) (ch - 0xFEE0);
            } else if (ch == '\u3000') {
                ch = ' ';
            }
            folded.append(ch);
        }
        return folded.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * 该成交可能命中的全部缓存键：公开查询的 courseId / categoryId 都是可选过滤，
     * 所以按目标物品实际 courseId/categoryId 的“精确过滤”与“不限制(null)”都会包含它。
     * 每条维度只取 {null, 实际值}（实际值为 null 时只留 null），做笛卡尔组合去重，最多 4 个键；
     * 比实际值更窄的其它过滤条件不可能包含这笔成交，无需失效。不依赖 Redis SCAN。
     */
    static Set<String> affectedCacheKeys(String specKey, Integer courseId, Integer categoryId) {
        List<Integer> courseFilters = new ArrayList<>();
        courseFilters.add(null);
        if (courseId != null) {
            courseFilters.add(courseId);
        }
        List<Integer> categoryFilters = new ArrayList<>();
        categoryFilters.add(null);
        if (categoryId != null) {
            categoryFilters.add(categoryId);
        }
        Set<String> keys = new LinkedHashSet<>();
        for (Integer course : courseFilters) {
            for (Integer category : categoryFilters) {
                keys.add(cacheKey(specKey, course, category));
            }
        }
        return keys;
    }

    /**
     * AGENTS 禁止事务内访问 Redis：只在提交成功后删除该成交可能命中的全部规格缓存键，
     * 失败/回滚不删（缓存仍与 DB 一致）。删除后下一次 /api/market/price 重新查库并回填。
     * 新排除的订单在本次返回中已由 DB 聚合直接排除。
     */
    private void invalidateAfterCommit(String specKey, Integer courseId, Integer categoryId) {
        Set<String> keys = affectedCacheKeys(specKey, courseId, categoryId);
        Runnable evict = () -> keys.forEach(cache::del);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evict.run();
                }
            });
        } else {
            evict.run();
        }
    }
}
