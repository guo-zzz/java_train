package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.IdempotencyRecord;
import edu.csu.campusloop.mapper.IdempotencyRecordMapper;
import edu.csu.campusloop.util.TimeUtil;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {
    static final int PROCESSING = Statuses.Idempotency.PROCESSING.code();
    static final int SUCCESS = Statuses.Idempotency.SUCCESS.code();
    static final int FAILED = Statuses.Idempotency.FAILED.code();
    public static final String VERIFY_ARCHIVE_API = "API-034:verified";
    private final IdempotencyRecordMapper records;
    private final SafeJson safeJson;
    private final ObjectMapper mapper;
    private final TransactionTemplate reservation;

    public IdempotencyService(IdempotencyRecordMapper records, SafeJson safeJson, ObjectMapper mapper,
                              PlatformTransactionManager manager) {
        this.records = records;
        this.safeJson = safeJson;
        this.mapper = mapper;
        this.reservation = new TransactionTemplate(manager);
        this.reservation.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public enum Decision { NEW, REPLAY, CONFLICT }

    public record AcquireResult(Decision decision, Integer recordId, String responseJson) {
    }

    public AcquireResult tryAcquire(String api, String key, String hash) {
        BizException.isTrue(key != null && !key.isBlank() && key.length() <= 64 &&
                key.codePoints().allMatch(c -> c >= 33 && c <= 126), ResultCode.PARAM_ERROR);
        int userId = UserContext.require().userId();
        return Objects.requireNonNull(reservation.execute(status -> {
            var row = new IdempotencyRecord();
            row.userId = userId;
            row.apiKey = api;
            row.requestKey = key;
            row.requestHash = hash;
            row.status = PROCESSING;
            row.expiresAt = TimeUtil.now().plusHours(24);
            try {
                if (records.insert(row) != 1) {
                    throw new BizException(ResultCode.SYSTEM_ERROR);
                }
                return new AcquireResult(Decision.NEW, row.id, null);
            } catch (DuplicateKeyException duplicate) {
                var existing = records.findRequest(userId, api, key);
                if (existing != null && existing.status == SUCCESS && hash.equals(existing.requestHash)) {
                    return new AcquireResult(Decision.REPLAY, existing.id, existing.responseJson);
                }
                return new AcquireResult(Decision.CONFLICT, null, null);
            }
        }));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void markSuccess(Integer recordId, Result<?> response) {
        BizException.isTrue(records.complete(recordId, SUCCESS, safeJson.response(response)) == 1,
                ResultCode.SYSTEM_ERROR);
    }

    public void markFail(Integer recordId) {
        reservation.executeWithoutResult(status ->
                BizException.isTrue(records.complete(recordId, FAILED, null) == 1, ResultCode.SYSTEM_ERROR));
    }

    public Object replay(String json, JavaType type) {
        return mapper.readValue(json, type);
    }

    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpired(int limit) {
        return records.cleanupExpired(TimeUtil.now(), VERIFY_ARCHIVE_API, limit);
    }
}
