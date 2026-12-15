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

    long countMine(@Param("userId") Integer userId, @Param("status") Integer status);
    java.util.List<edu.csu.campusloop.vo.DepartureSummary> findMine(@Param("userId") Integer userId,
                                                                    @Param("status") Integer status,
                                                                    @Param("offset") long offset,
                                                                    @Param("limit") int limit);
    edu.csu.campusloop.vo.DepartureSummary findSummary(@Param("id") Integer id);
    int updateBasic(DepartureList row);
    int close(@Param("id") Integer id);
}
