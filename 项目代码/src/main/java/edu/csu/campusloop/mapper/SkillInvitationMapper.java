package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.SkillInvitation;
import edu.csu.campusloop.vo.InvitationView;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SkillInvitationMapper {
    SkillInvitation findById(@Param("id") Integer id);
    int insert(SkillInvitation row);

    SkillInvitation findForUpdate(@Param("id") Integer id);

    InvitationView findViewById(@Param("id") Integer id, @Param("viewerId") Integer viewerId);

    long countList(@Param("userId") Integer userId, @Param("role") String role,
                   @Param("status") Integer status);

    List<InvitationView> findList(@Param("userId") Integer userId, @Param("role") String role,
                                  @Param("status") Integer status,
                                  @Param("offset") long offset, @Param("limit") int limit);

    int updateStatus(@Param("id") Integer id, @Param("oldStatus") int oldStatus,
                     @Param("nextStatus") int nextStatus);

    int finishParty(@Param("id") Integer id, @Param("fromParty") boolean fromParty);

    int complete(@Param("id") Integer id, @Param("finishedAt") LocalDateTime finishedAt);
}
