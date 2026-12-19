package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Favorite;
import edu.csu.campusloop.vo.FavoriteItemView;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FavoriteMapper {
    long countMine(@Param("userId") Integer userId);
    List<FavoriteItemView> findMine(@Param("userId") Integer userId, @Param("offset") long offset,
                                    @Param("limit") int limit);

    Favorite findById(@Param("id") Integer id);
    int insert(Favorite row);

    /** 按唯一键 user_id + item_id 取当前收藏行，含已取消的行。 */
    Favorite findByUserAndItem(@Param("userId") Integer userId, @Param("itemId") Integer itemId);

    /** 收藏行不删除，只切换 status：1 收藏中、0 已取消。 */
    int updateStatus(@Param("id") Integer id, @Param("status") int status);

    /** 并发收藏同一物品时靠唯一键收敛，不因重复插入失败。 */
    int upsert(@Param("userId") Integer userId, @Param("itemId") Integer itemId, @Param("status") int status);
}
