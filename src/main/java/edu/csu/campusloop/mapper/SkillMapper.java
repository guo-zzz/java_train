package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Skill;
import edu.csu.campusloop.query.SkillQuery;
import edu.csu.campusloop.vo.SkillSummary;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SkillMapper {
    Skill findById(@Param("id") Integer id);
    int insert(Skill row);

    Skill findForUpdate(@Param("id") Integer id);

    long countOpen(@Param("userId") Integer userId, @Param("skillType") Integer skillType);

    long countPublic(@Param("query") SkillQuery query);

    List<SkillSummary> findPublic(@Param("viewerId") Integer viewerId,
                                   @Param("query") SkillQuery query, @Param("offset") long offset,
                                  @Param("limit") int limit);

    boolean existsReverseOpen(@Param("userId") Integer userId, @Param("name") String name,
                              @Param("reverseType") Integer reverseType);

    int update(@Param("row") Skill row, @Param("oldStatus") int oldStatus);

    int close(@Param("id") Integer id, @Param("userId") Integer userId);
}
