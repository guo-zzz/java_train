package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Club;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ClubMapper {
    Club findById(@Param("id") Integer id);
    int insert(Club row);

    Club findForUpdate(@Param("id") Integer id);
    String historicalName(@Param("id") Integer id);

    /** 判重：uk_club_name(name, campus)。 */
    Club findByNameAndCampus(@Param("name") String name, @Param("campus") String campus);

    int update(Club row);

    /** F12 社团维护列表：关键字匹配名称，状态可选。 */
    java.util.List<Club> findList(@Param("keyword") String keyword, @Param("status") Integer status);
}
