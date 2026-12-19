package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.OperLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OperLogMapper {
    OperLog findById(@Param("id") Integer id);
    int insert(OperLog row);

    int exportUpperId();
    java.util.List<OperLog> exportRows(@Param("query") edu.csu.campusloop.query.LogQuery query,
                                      @Param("after") int after, @Param("upper") int upper, @Param("limit") int limit);

    long countPage(@Param("query") edu.csu.campusloop.query.LogQuery query);
    java.util.List<edu.csu.campusloop.vo.OperLogView> findPage(@Param("query") edu.csu.campusloop.query.LogQuery query,
                                                              @Param("offset") long offset,
                                                              @Param("limit") int limit);
}
