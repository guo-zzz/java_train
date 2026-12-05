package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.CreditAppeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CreditAppealMapper {
    CreditAppeal findById(@Param("id") Integer id);
    int insert(CreditAppeal row);
}
