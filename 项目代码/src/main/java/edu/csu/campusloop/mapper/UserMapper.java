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

    /** 管理员认证复核：仅当当前状态仍为待复核时生效，并发重复复核只有一次成功。 */
    int auditVerification(@Param("id") Integer id, @Param("expected") int expected, @Param("next") int next);

    /** 管理员启停账号。 */
    int updateStatus(@Param("id") Integer id, @Param("status") int status);

    /** 本人可改项：联系方式、头像、校区。传 null 的项写为 NULL（清空），未提交的字段由服务层补回原值。 */
    int updateProfile(@Param("id") Integer id, @Param("phone") String phone,
                      @Param("avatarPath") String avatarPath, @Param("campus") String campus);

    /** 仅更新头像相对路径，不触碰资料中的其他字段。 */
    int updateAvatar(@Param("id") Integer id, @Param("avatarPath") String avatarPath);

    /** 改密写入新摘要。 */
    int updatePassword(@Param("id") Integer id, @Param("passwordHash") String passwordHash);

    int addCredit(@Param("id") Integer id, @Param("delta") int delta);
    Integer creditBalance(@Param("id") Integer id);
    java.util.List<Integer> activeClubUsers(@Param("clubId") Integer clubId);

    java.util.List<Integer> activeAdmins();

    /** F12 认证复核与账号启停的列表查询，条件为可选项。 */
    java.util.List<User> findAdminPage(@Param("verifyStatus") Integer verifyStatus, @Param("status") Integer status,
                                       @Param("keyword") String keyword, @Param("offset") int offset,
                                       @Param("limit") int limit);

    int countAdminPage(@Param("verifyStatus") Integer verifyStatus, @Param("status") Integer status,
                       @Param("keyword") String keyword);
}
