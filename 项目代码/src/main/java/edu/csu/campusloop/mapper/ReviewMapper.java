package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Review;
import edu.csu.campusloop.entity.CreditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {
    Review findById(@Param("id") Integer id);
    int insert(Review row);

    Review findByOrderAndFrom(@Param("orderId") Integer orderId, @Param("fromUserId") Integer fromUserId);
    Review findBySwapAndFrom(@Param("swapGroupId") Integer swapGroupId, @Param("fromUserId") Integer fromUserId);

    /** 三人组评价对象：我收到的物品的供给方 user_id；不是成员或关系缺失时返回 null。 */
    Integer findSwapProvider(@Param("groupId") Integer groupId, @Param("actorId") Integer actorId);

    /**
     * 同一评价人→同一被评价人最近一笔实际记入的好评积分流水。
     * 只认 credit_log 中 biz_type=review、good_review、delta>0；未加分评价没有流水，因此不会重置窗口。
     * 反方向由 from_user_id/to_user_id 区分，独立计算。
     */
    CreditLog findLatestGoodReviewCredit(@Param("fromUserId") Integer fromUserId,
                                         @Param("toUserId") Integer toUserId);

    long countPublic(@Param("targetUserId") Integer targetUserId);
    java.util.List<ReviewListRow> findPublic(@Param("targetUserId") Integer targetUserId,
                                             @Param("offset") long offset, @Param("limit") int limit);
}
