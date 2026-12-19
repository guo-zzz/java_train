package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ChatBlock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ChatBlockMapper {
    ChatBlock findById(@Param("id") Integer id);
    int insert(ChatBlock row);

    boolean existsActiveBetween(@Param("userA") Integer userA, @Param("userB") Integer userB);
    int upsert(@Param("userId") Integer userId, @Param("blockedUserId") Integer blockedUserId,
               @Param("status") int status);
}
