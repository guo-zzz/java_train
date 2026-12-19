package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Demand;
import edu.csu.campusloop.vo.DemandSummary;
import edu.csu.campusloop.vo.HotDemandView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DemandMapper {
    long countPending();
    List<Demand> pending(@Param("offset") long offset, @Param("limit") int limit);
    int audit(@Param("row") Demand row);
    Demand findById(@Param("id") Integer id);
    Demand findForUpdate(@Param("id") Integer id);
    int insert(Demand row);

    List<Integer> dueIds(@Param("now") LocalDateTime now, @Param("limit") int limit);
    int expire(@Param("id") Integer id, @Param("now") LocalDateTime now);
    int satisfy(@Param("id") Integer id, @Param("now") LocalDateTime now);

    int updateSubmission(@Param("row") Demand row, @Param("oldStatus") int oldStatus);
    int withdraw(@Param("id") Integer id, @Param("userId") Integer userId,
                 @Param("oldStatus") int oldStatus);
    int markFirstResponse(@Param("id") Integer id, @Param("now") LocalDateTime now);

    long countPublic(@Param("campus") String campus, @Param("categoryId") Integer categoryId,
                     @Param("now") LocalDateTime now);
    List<DemandSummary> findPublic(@Param("viewerId") Integer viewerId,
                                   @Param("campus") String campus, @Param("categoryId") Integer categoryId,
                                   @Param("now") LocalDateTime now,
                                   @Param("offset") long offset, @Param("limit") int limit);
    long countMine(@Param("userId") Integer userId, @Param("campus") String campus,
                   @Param("categoryId") Integer categoryId);
    List<DemandSummary> findMine(@Param("userId") Integer userId, @Param("campus") String campus,
                                 @Param("categoryId") Integer categoryId,
                                 @Param("offset") long offset, @Param("limit") int limit);
    List<DemandSummary> findSimilar(@Param("userId") Integer userId, @Param("campus") String campus,
                                    @Param("categoryId") Integer categoryId,
                                    @Param("courseId") Integer courseId, @Param("specKey") String specKey,
                                    @Param("excludeId") Integer excludeId,
                                    @Param("now") LocalDateTime now);
    DemandSummary findSummary(@Param("id") Integer id);
    List<HotDemandView> findHot(@Param("campus") String campus,
                                @Param("categoryId") Integer categoryId,
                                @Param("now") LocalDateTime now);
}
