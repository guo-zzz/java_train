package edu.csu.campusloop.mapper;

import edu.csu.campusloop.entity.Donation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DonationMapper {
    Donation findById(@Param("id") Integer id);
    int insert(Donation row);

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
