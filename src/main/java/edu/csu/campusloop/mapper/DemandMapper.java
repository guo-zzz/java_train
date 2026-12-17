package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Demand;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DemandMapper {
    Demand findById(@Param("id") Integer id);
    int insert(Demand row);

    java.util.List<Integer> dueIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    int expire(@Param("id") Integer id, @Param("now") java.time.LocalDateTime now);
    int satisfy(@Param("id") Integer id, @Param("now") java.time.LocalDateTime now);

    Demand findForUpdate(@Param("id") Integer id);
}
