package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.DemandMatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DemandMatchMapper {
    DemandMatch findById(@Param("id") Integer id);
    int insert(DemandMatch row);

    int invalidate(@Param("demandId") Integer demandId, @Param("keepItemId") Integer keepItemId);
    int satisfy(@Param("demandId") Integer demandId, @Param("itemId") Integer itemId);

    int orderMatch(@Param("demand") Integer demand, @Param("item") Integer item, @Param("owner") Integer owner);

    int releaseMatch(@Param("demand") Integer demand, @Param("item") Integer item);
}
