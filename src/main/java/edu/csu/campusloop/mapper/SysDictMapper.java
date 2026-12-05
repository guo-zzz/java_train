package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SysDict;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysDictMapper {
    SysDict findById(@Param("id") Integer id);
    int insert(SysDict row);

    SysDict findEnabled(@Param("type") String type, @Param("code") String code);
    java.util.List<SysDict> listEnabled(@Param("type") String type);
}
