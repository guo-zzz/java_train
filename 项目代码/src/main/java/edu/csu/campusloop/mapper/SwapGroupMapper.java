package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SwapGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SwapGroupMapper {
    SwapGroup findById(@Param("id") Integer id);
    int insert(SwapGroup row);

    SwapGroup findForUpdate(@Param("id") Integer id);

    int change(@Param("g") SwapGroup g, @Param("keepTime") boolean keepTime);

    java.util.List<SwapGroup> mine(@Param("uid") Integer uid, @Param("campus") String campus, @Param("item") Integer item);

    java.util.List<Integer> dueIds(@Param("now") java.time.LocalDateTime now, @Param("limit") Integer limit);
}
