package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {
    User findById(@Param("id") Integer id);
    int insert(User row);

    User findSessionUser(@Param("id") Integer id);
    User findPublisherForUpdate(@Param("id") Integer id);
    User findByUsernameForUpdate(@Param("username") String username);
    int recordLogin(@Param("id") Integer id, @Param("failedCount") int failedCount,
                    @Param("lockedUntil") java.time.LocalDateTime lockedUntil);
    int submitVerification(@Param("id") Integer id, @Param("realName") String realName,
                           @Param("studentNo") String studentNo, @Param("previous") int previous,
                           @Param("pending") int pending);

    int addCredit(@Param("id") Integer id, @Param("delta") int delta);
    Integer creditBalance(@Param("id") Integer id);
    java.util.List<Integer> activeClubUsers(@Param("clubId") Integer clubId);

    java.util.List<Integer> activeAdmins();
}
