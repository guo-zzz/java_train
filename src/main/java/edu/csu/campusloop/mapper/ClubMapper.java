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

    /** 公开列表（API-117）：可按校区与状态过滤，status 为空时返回全部（含暂停）。 */
    java.util.List<Club> listPublic(@Param("campus") String campus, @Param("status") Integer status);
}
