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
}
