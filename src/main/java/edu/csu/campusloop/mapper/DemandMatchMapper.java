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
}
