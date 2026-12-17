package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Donation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DonationMapper {
    Donation findById(@Param("id") Integer id);
    Donation findForUpdate(@Param("id") Integer id);
    int insert(Donation row);

    /** 社团审核：待审 → 待收货/拒收；拒收同时释放占用。 */
    int approve(@Param("id") Integer id, @Param("reviewerId") Integer reviewerId, @Param("remark") String remark);
    int reject(@Param("id") Integer id, @Param("reviewerId") Integer reviewerId, @Param("remark") String remark);
    /** 未入库撤销；仅待审/待收货可撤销，撤销后释放占用。 */
    int cancel(@Param("id") Integer id, @Param("reason") String reason);
    /** 实际收货入库：待收货 → 已入库，登记凭证号与验真令牌摘要，进入待生成凭证状态。 */
    int receive(@Param("id") Integer id, @Param("receivedBy") Integer receivedBy,
                @Param("receivedAt") java.time.LocalDateTime receivedAt, @Param("warehouseRef") String warehouseRef,
                @Param("certificateNo") String certificateNo, @Param("certificateHash") String certificateHash,
                @Param("remark") String remark);

    long countList(@Param("donorId") Integer donorId, @Param("clubId") Integer clubId,
                   @Param("query") edu.csu.campusloop.query.DonationListQuery query);
    java.util.List<edu.csu.campusloop.vo.DonationSummary> findList(@Param("donorId") Integer donorId,
                                                                   @Param("clubId") Integer clubId,
                                                                   @Param("query") edu.csu.campusloop.query.DonationListQuery query,
                                                                   @Param("offset") long offset,
                                                                   @Param("limit") int limit);
    edu.csu.campusloop.vo.DonationSummary findSummary(@Param("id") Integer id);

    Donation findReceivedByCertificateNo(@Param("number") String number);
    Donation findReceivedByCertificateHash(@Param("hash") String hash);
    java.util.List<Integer> pendingCertificateIds(@Param("limit") int limit);
    int markCertificateReady(@Param("id") Integer id, @Param("number") String number,
                             @Param("hash") String hash, @Param("path") String path);
    int markCertificateFailed(@Param("id") Integer id);

    int exportUpperId();
    java.util.List<DonationLedgerRow> exportRows(@Param("from") java.time.LocalDateTime from,
            @Param("until") java.time.LocalDateTime until, @Param("clubId") Integer clubId,
            @Param("after") int after, @Param("upper") int upper, @Param("limit") int limit);
}
