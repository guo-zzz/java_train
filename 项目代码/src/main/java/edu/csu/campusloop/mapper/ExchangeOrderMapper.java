package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.ExchangeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExchangeOrderMapper {
    ExchangeOrder findById(@Param("id") Integer id);
    int insert(ExchangeOrder row);

    ExchangeOrder findForUpdate(@Param("id") Integer id);
    java.util.List<Integer> dueIds(@Param("now") java.time.LocalDateTime now, @Param("limit") int limit);
    int closeOverdue(@Param("id") Integer id, @Param("expectedStatus") int expectedStatus,
                     @Param("reason") String reason, @Param("now") java.time.LocalDateTime now);
    int verifyParty(@Param("id") Integer id, @Param("fromParty") boolean fromParty,
                    @Param("verifiedAt") java.time.LocalDateTime verifiedAt);
    int finishSignoff(@Param("id") Integer id, @Param("finishedAt") java.time.LocalDateTime finishedAt);

    long countOrders(@Param("uid") Integer uid, @Param("role") String role, @Param("status") Integer status);

    java.util.List<ExchangeOrder> listOrders(@Param("uid") Integer uid, @Param("role") String role, @Param("status") Integer status, @Param("offset") long offset, @Param("limit") Integer limit);

    int change(@Param("o") ExchangeOrder o, @Param("keepTime") boolean keepTime);

    boolean busy(@Param("uid") Integer uid, @Param("slot") java.time.LocalDateTime slot, @Param("orderId") Integer orderId, @Param("groupId") Integer groupId);
}
