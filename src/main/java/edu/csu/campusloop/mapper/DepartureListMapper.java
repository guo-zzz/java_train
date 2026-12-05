package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.DepartureList;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DepartureListMapper {
    DepartureList findById(@Param("id") Integer id);
    int insert(DepartureList row);

    java.util.List<Integer> reminderIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    java.util.List<Integer> dueResolvedIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    DepartureList findForUpdate(@Param("id") Integer id);
    int markDueHandled(@Param("id") Integer id, @Param("now") java.time.LocalDateTime now);
}
