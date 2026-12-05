package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.ExchangeOrder;
import edu.csu.campusloop.entity.IdempotencyRecord;
import edu.csu.campusloop.mapper.IdempotencyRecordMapper;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.vo.VerifyView;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class OrderVerificationArchive {
    private final IdempotencyRecordMapper records;
    private final OwnershipGuard ownership;
    private final ObjectMapper mapper;
    private final SafeJson safeJson;

    public OrderVerificationArchive(IdempotencyRecordMapper records, OwnershipGuard ownership,
                                    ObjectMapper mapper, SafeJson safeJson) {
        this.records = records;
        this.ownership = ownership;
        this.mapper = mapper;
        this.safeJson = safeJson;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public VerifyView replay(ExchangeOrder lockedOrder, String credential) {
        ownership.requireParticipant(lockedOrder.fromUserId, lockedOrder.toUserId);
        var record = records.findRequest(UserContext.require().userId(),
                IdempotencyService.VERIFY_ARCHIVE_API, lockedOrder.orderNo);
        if (record == null) {
            return null;
        }
        BizException.isTrue(HashUtil.sha256(credential).equals(record.requestHash), ResultCode.INVALID_VERIFY_TOKEN);
        return mapper.treeToValue(mapper.readTree(record.responseJson).get("data"), VerifyView.class);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void save(ExchangeOrder lockedOrder, String credential, VerifyView firstResponse) {
        ownership.requireParticipant(lockedOrder.fromUserId, lockedOrder.toUserId);
        var row = new IdempotencyRecord();
        row.userId = UserContext.require().userId();
        row.apiKey = IdempotencyService.VERIFY_ARCHIVE_API;
        row.requestKey = lockedOrder.orderNo;
        row.requestHash = HashUtil.sha256(credential);
        row.status = IdempotencyService.SUCCESS;
        row.responseJson = safeJson.response(Result.ok(firstResponse));
        row.expiresAt = LocalDateTime.of(9999, 12, 31, 0, 0);
        BizException.isTrue(records.insert(row) == 1, ResultCode.SYSTEM_ERROR);
    }
}
