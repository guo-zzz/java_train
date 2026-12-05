package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.NotifyOutbox;
import edu.csu.campusloop.mapper.NotifyOutboxMapper;
import edu.csu.campusloop.util.JsonUtil;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotifyOutboxService {
    private final NotifyOutboxMapper outbox;
    private final JsonUtil json;

    public NotifyOutboxService(NotifyOutboxMapper outbox, JsonUtil json) {
        this.outbox = outbox;
        this.json = json;
    }

    public record Payload(String title, String content) {
        public Payload {
            BizException.isTrue(title != null && !title.isBlank() && title.length() <= 100
                    && content != null && !content.isBlank() && content.length() <= 500, ResultCode.PARAM_ERROR);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean enqueue(String eventKey, Integer userId, String type, String bizType, Integer bizId, Payload payload) {
        var row = new NotifyOutbox();
        row.eventKey = eventKey;
        row.userId = userId;
        row.notifyType = type;
        row.bizType = bizType;
        row.bizId = bizId;
        row.payloadJson = json.toJson(payload);
        try {
            BizException.isTrue(outbox.insert(row) == 1, ResultCode.SYSTEM_ERROR);
            return true;
        } catch (DuplicateKeyException duplicateEvent) {
            return false;
        }
    }
}
