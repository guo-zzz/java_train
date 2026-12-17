package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.CreditAppeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CreditAppealMapper {
    CreditAppeal findById(@Param("id") Integer id);
    int insert(CreditAppeal row);

    CreditAppeal findForUpdate(@Param("id") Integer id);

    boolean submitted(@Param("id") Integer id);

    long total(@Param("uid") Integer uid, @Param("status") Integer status);

    java.util.List<CreditAppeal> list(@Param("uid") Integer uid, @Param("status") Integer status, @Param("offset") long offset, @Param("limit") Integer limit);

    int decide(@Param("a") CreditAppeal a);
}
