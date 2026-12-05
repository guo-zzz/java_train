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
    java.util.List<Integer> liveIdsForShare(@Param("ownerId") Integer ownerId, @Param("limit") int limit);

    int updateSubmission(@Param("row") Item row, @Param("oldStatus") int oldStatus);
    boolean hasActiveTrade(@Param("id") Integer id);
    int softDelete(@Param("id") Integer id, @Param("ownerId") Integer ownerId, @Param("oldStatus") int oldStatus);
    long countMine(@Param("ownerId") Integer ownerId, @Param("status") Integer status);
    java.util.List<Item> findMine(@Param("ownerId") Integer ownerId, @Param("status") Integer status,
                                  @Param("offset") long offset, @Param("limit") int limit);
    String historicalTitle(@Param("id") Integer id);
    long countPublic(@Param("query") edu.csu.campusloop.query.ItemSearchQuery query);
    java.util.List<Item> findPublic(@Param("query") edu.csu.campusloop.query.ItemSearchQuery query,
                                   @Param("offset") long offset, @Param("limit") int limit);

    long countPending(@Param("categoryId") Integer categoryId);
    java.util.List<Item> findPending(@Param("categoryId") Integer categoryId,
                                     @Param("offset") long offset, @Param("limit") int limit);
    java.util.List<Integer> findLiveIdsForUpdate(@Param("ownerId") Integer ownerId);
    int auditPass(@Param("id") Integer id, @Param("expected") int expected);
    int auditReject(@Param("id") Integer id, @Param("expected") int expected, @Param("remark") String remark);
}
