package edu.csu.campusloop.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** E08 市场价只读聚合与 API-120 异常成交排除的专用 Mapper。 */
@Mapper
public interface MarketPriceMapper {
    /**
     * 聚合 o.finished_at 落在 [since, now] 内的有效已完成寄售样本。
     * courseId / categoryId 为 null 时不按该维度过滤；specKey 由 Service 校验并 strip。
     */
    MarketPriceAggregate aggregate(@Param("specKey") String specKey, @Param("courseId") Integer courseId,
                                   @Param("categoryId") Integer categoryId, @Param("since") java.time.LocalDateTime since,
                                   @Param("now") java.time.LocalDateTime now);

    /** 读取目标物品规格（含已软删物品，供排除后的重算定位规格）；不存在返回 null。 */
    MarketItemSpec findItemSpec(@Param("itemId") Integer itemId);

    /** 条件排除：仅未删除的已完成正金额寄售单、且尚未排除时影响 1 行。 */
    int exclude(@Param("orderId") Integer orderId, @Param("reason") String reason);
}
