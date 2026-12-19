package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Notify;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotifyMapper {
    Notify findById(@Param("id") Integer id);
    int insert(Notify row);

    long countPage(@Param("userId") Integer userId, @Param("notifyType") String notifyType);
    java.util.List<Notify> findPage(@Param("userId") Integer userId, @Param("notifyType") String notifyType,
                                   @Param("offset") long offset, @Param("limit") int limit);
    int markRead(@Param("id") Integer id, @Param("userId") Integer userId);
    int markAllRead(@Param("userId") Integer userId, @Param("notifyType") String notifyType);
    int countUnread(@Param("userId") Integer userId);
}
