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
    int resolveOrderItem(@Param("id") Integer id, @Param("orderId") Integer orderId, @Param("nextStatus") int nextStatus);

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
}
