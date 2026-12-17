package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.DemandMatch;
import edu.csu.campusloop.vo.MatchView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DemandMatchMapper {
    boolean sameSpecification(@Param("demandId") Integer demandId, @Param("itemId") Integer itemId);
    DemandMatch findById(@Param("id") Integer id);
    int insert(DemandMatch row);
    List<DemandMatch> candidates(@Param("demandId") Integer demandId, @Param("itemId") Integer itemId,
                                 @Param("limit") Integer limit);
    int renew(@Param("id") Integer id);

    int invalidate(@Param("demandId") Integer demandId, @Param("keepItemId") Integer keepItemId);
    int satisfy(@Param("demandId") Integer demandId, @Param("itemId") Integer itemId);

    DemandMatch findByDemandAndItem(@Param("demandId") Integer demandId,
                                    @Param("itemId") Integer itemId);
    DemandMatch findByDemandAndItemForUpdate(@Param("demandId") Integer demandId,
                                             @Param("itemId") Integer itemId);
    List<Integer> activeSupplierIds(@Param("demandId") Integer demandId);
    long countMatches(@Param("demandId") Integer demandId, @Param("ownerId") Integer ownerId,
                      @Param("supplierId") Integer supplierId);
    List<MatchView> findMatches(@Param("demandId") Integer demandId, @Param("ownerId") Integer ownerId,
                                @Param("supplierId") Integer supplierId,
                                @Param("offset") long offset, @Param("limit") int limit);
    MatchView findViewById(@Param("id") Integer id);
    int orderMatch(@Param("demand") Integer demand, @Param("item") Integer item, @Param("owner") Integer owner);

    int releaseMatch(@Param("demand") Integer demand, @Param("item") Integer item);
}
