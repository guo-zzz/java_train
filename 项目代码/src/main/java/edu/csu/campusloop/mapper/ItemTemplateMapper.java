package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ItemTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ItemTemplateMapper {
    ItemTemplate findById(@Param("id") Integer id);
    int insert(ItemTemplate row);

    long countEnabled(@Param("categoryId") Integer categoryId, @Param("courseId") Integer courseId);
    java.util.List<ItemTemplate> findEnabled(@Param("categoryId") Integer categoryId, @Param("courseId") Integer courseId,
                                            @Param("offset") long offset, @Param("limit") int limit);

    ItemTemplate findForUpdate(@Param("id") Integer id);
    int update(ItemTemplate row);
}
