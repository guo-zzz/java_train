package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Item;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemMapper {
    Item findById(@Param("id") Integer id);
    int insert(Item row);

    Item findForUpdate(@Param("id") Integer id);
    int reserve(@Param("id") Integer id, @Param("ownerId") Integer ownerId,
                @Param("lockType") String lockType, @Param("lockRefId") Integer lockRefId);
    int resolveReservation(@Param("id") Integer id, @Param("lockType") String lockType,
                           @Param("lockRefId") Integer lockRefId, @Param("nextStatus") int nextStatus);
    int transitionUnreserved(@Param("id") Integer id, @Param("oldStatus") int oldStatus,
                             @Param("nextStatus") int nextStatus, @Param("auditRemark") String auditRemark);
    /** 仅给仍可公开展示的物品累计一次浏览；不改变业务状态。 */
    int incrementViewCount(@Param("id") Integer id);
    /** 占用发布额度的物品：待审、在售、锁定均计入。发布者行锁内读取，供发布/重提/审核串行判断上限。 */
    java.util.List<Integer> occupyingIds(@Param("ownerId") Integer ownerId, @Param("limit") int limit);

    int updateSubmission(@Param("row") Item row, @Param("oldStatus") int oldStatus);
    boolean hasActiveTrade(@Param("id") Integer id);
    int softDelete(@Param("id") Integer id, @Param("ownerId") Integer ownerId, @Param("oldStatus") int oldStatus);
    long countMine(@Param("ownerId") Integer ownerId, @Param("status") Integer status);
    java.util.List<Item> findMine(@Param("ownerId") Integer ownerId, @Param("status") Integer status,
                                  @Param("offset") long offset, @Param("limit") int limit);
    String historicalTitle(@Param("id") Integer id);
    long countPublic(@Param("query") edu.csu.campusloop.query.ItemSearchQuery query);
    int countPublicByOwner(@Param("ownerId") Integer ownerId);
    java.util.List<Item> findPublic(@Param("query") edu.csu.campusloop.query.ItemSearchQuery query,
                                   @Param("offset") long offset, @Param("limit") int limit);

    long countPending(@Param("categoryId") Integer categoryId);
    java.util.List<Item> findPending(@Param("categoryId") Integer categoryId,
                                     @Param("offset") long offset, @Param("limit") int limit);

    java.util.List<Item> findByIds(@Param("ids") java.util.List<Integer> ids);

    String cycleStart(@Param("uid") Integer uid, @Param("item") Integer item, @Param("campus") String campus);
}
