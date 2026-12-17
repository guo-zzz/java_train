package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.CreditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CreditLogMapper {
    CreditLog findById(@Param("id") Integer id);
    CreditLog findByEventKey(@Param("eventKey") String eventKey);
    int insert(CreditLog row);

    long countByUser(@Param("userId") Integer userId);
    java.util.List<CreditLog> findByUser(@Param("userId") Integer userId,
                                        @Param("offset") long offset, @Param("limit") int limit);

    java.time.LocalDateTime lastAward(@Param("sender") Integer sender, @Param("target") Integer target);
}
