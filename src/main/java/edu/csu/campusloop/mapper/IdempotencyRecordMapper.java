package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.IdempotencyRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IdempotencyRecordMapper {
    IdempotencyRecord findById(@Param("id") Integer id);
    int insert(IdempotencyRecord row);

    IdempotencyRecord findRequest(@Param("userId") Integer userId, @Param("apiKey") String apiKey,
                                  @Param("requestKey") String requestKey);
    int complete(@Param("id") Integer id, @Param("status") int status, @Param("responseJson") String responseJson);
    int cleanupExpired(@Param("now") java.time.LocalDateTime now, @Param("archiveApi") String archiveApi,
                       @Param("limit") int limit);
}
