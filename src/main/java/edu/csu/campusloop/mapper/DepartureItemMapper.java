package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.DepartureItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DepartureItemMapper {
    DepartureItem findById(@Param("id") Integer id);
    int insert(DepartureItem row);

    java.util.List<Integer> dueIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    DepartureItem findForUpdate(@Param("id") Integer id);
    int resolve(@Param("id") Integer id, @Param("status") int status, @Param("keepActive") boolean keepActive);

    /** 含已软删行：编辑清单时既要判断在册明细，也要能复活曾经移除的同一件物品。 */
    java.util.List<DepartureItem> findByListId(@Param("listId") Integer listId);
    DepartureItem findActiveByItem(@Param("itemId") Integer itemId);
    int softDelete(@Param("listId") Integer listId, @Param("itemId") Integer itemId);
    int revive(DepartureItem row);
    int updateAuthorization(@Param("id") Integer id, @Param("authorized") int authorized,
                            @Param("clubId") Integer clubId);
    /** 快捐申请终结时推进离校明细并释放有效清单占用。 */
    int resolveDonation(@Param("id") Integer id, @Param("status") int status);
    int releaseUnlinked(@Param("listId") Integer listId);
}
