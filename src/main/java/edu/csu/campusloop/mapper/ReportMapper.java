package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Report;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportMapper {
    Report findById(@Param("id") Integer id);
    int insert(Report row);
}
