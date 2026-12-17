package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Item;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RecommendMapper {
    List<Item> findByCategory(@Param("categoryId") Integer categoryId, @Param("campus") String campus,
                              @Param("excludeOwnerId") Integer excludeOwnerId, @Param("limit") int limit);

    List<Item> findByCourse(@Param("courseId") Integer courseId, @Param("campus") String campus,
                            @Param("excludeOwnerId") Integer excludeOwnerId, @Param("limit") int limit);

    List<Item> findBySpec(@Param("specKey") String specKey, @Param("campus") String campus,
                          @Param("excludeOwnerId") Integer excludeOwnerId, @Param("limit") int limit);

    /** excludeOwnerId 为 null 时用于公开热门榜；推荐降级会排除当前用户。 */
    List<Item> findHot(@Param("campus") String campus, @Param("excludeOwnerId") Integer excludeOwnerId,
                       @Param("limit") int limit);
}
