package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.CreditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CreditLogMapper {
    CreditLog findById(@Param("id") Integer id);
    CreditLog findByEventKey(@Param("eventKey") String eventKey);
    int insert(CreditLog row);
    boolean hasPublishCredit(@Param("userId") Integer userId, @Param("itemId") Integer itemId);
}
