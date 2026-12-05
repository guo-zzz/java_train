package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.NotifyOutbox;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotifyOutboxMapper {
    NotifyOutbox findById(@Param("id") Integer id);
    int insert(NotifyOutbox row);

    java.util.List<Integer> dueIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    NotifyOutbox findForUpdate(@Param("id") Integer id);
    int delivered(@Param("id") Integer id, @Param("previousStatus") int previousStatus);
    int reschedule(@Param("id") Integer id, @Param("previousStatus") int previousStatus,
                   @Param("status") int status, @Param("retryCount") int retryCount,
                   @Param("nextRetryAt") java.time.LocalDateTime nextRetryAt, @Param("lastError") String lastError);
}
