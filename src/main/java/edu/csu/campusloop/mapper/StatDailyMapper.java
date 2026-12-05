package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.StatDaily;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StatDailyMapper {
    StatDaily findById(@Param("id") Integer id);
    int insert(StatDaily row);

    int resetDay(@Param("day") java.time.LocalDate day);
    int aggregateDay(@Param("day") java.time.LocalDate day);

    int exportUpperId();
    java.util.List<StatDaily> exportRows(@Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to,
                                         @Param("campus") String campus, @Param("after") int after,
                                         @Param("upper") int upper, @Param("limit") int limit);
    java.util.List<StatDaily> trend(@Param("from") java.time.LocalDate from,
                                    @Param("to") java.time.LocalDate to, @Param("campus") String campus);
}
