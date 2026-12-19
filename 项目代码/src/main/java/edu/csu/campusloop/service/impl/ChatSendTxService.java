package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ChatSendDto;
import edu.csu.campusloop.entity.ChatMessage;
import edu.csu.campusloop.mapper.ChatBlockMapper;
import edu.csu.campusloop.mapper.ChatMemberMapper;
import edu.csu.campusloop.mapper.ChatMessageMapper;
import edu.csu.campusloop.mapper.ChatSessionMapper;
import edu.csu.campusloop.util.TimeUtil;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatSendTxService {
    private static final int SESSION_OPEN = Statuses.ChatSession.OPEN.code();
    private static final int MESSAGE_NORMAL = Statuses.ChatMessage.NORMAL.code();

    private final ChatSessionMapper sessions;
    private final ChatMemberMapper members;
    private final ChatMessageMapper messages;
    private final ChatBlockMapper blocks;
    private final OwnershipGuard ownership;
    private final NotifyOutboxService outbox;

    public ChatSendTxService(ChatSessionMapper sessions, ChatMemberMapper members, ChatMessageMapper messages,
                             ChatBlockMapper blocks, OwnershipGuard ownership, NotifyOutboxService outbox) {
        this.sessions = sessions;
        this.members = members;
        this.messages = messages;
        this.blocks = blocks;
        this.ownership = ownership;
        this.outbox = outbox;
    }

    /**
     * API-098 的事务核心。只返回 Integer messageId，避开 SafeJson 对 ChatMessageView 的隐私保护；
     * Redis 限流和命中 clientMessageId 的直接返回由非事务的 ChatServiceImpl.send 完成。
     */
    @Idempotent(api = "API-098")
    @Transactional(rollbackFor = Exception.class)
    public Result<Integer> send(ChatSendDto input) {
        var user = UserContext.require();
        Integer userId = user.userId();
        ownership.requireChatMember(input.sessionId());
        String content = normalizeContent(input.content());

        var session = sessions.findById(input.sessionId());
        BizException.isTrue(session != null, ResultCode.FORBIDDEN);
        BizException.isTrue(session.status != null && session.status == SESSION_OPEN, ResultCode.CHAT_CLOSED);
        BizException.isTrue(!blocks.existsActiveBetween(session.userLowId, session.userHighId),
                ResultCode.CHAT_CLOSED);

        ChatMessage existing = messages.findByClientMessageId(input.sessionId(), userId, input.clientMessageId());
        if (existing != null) {
            return Result.ok(existing.id);
        }

        var row = new ChatMessage();
        row.sessionId = input.sessionId();
        row.senderId = userId;
        row.clientMessageId = input.clientMessageId();
        row.content = content;
        row.status = MESSAGE_NORMAL;
        try {
            BizException.isTrue(messages.insert(row) == 1 && row.id != null, ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException duplicate) {
            ChatMessage winner = messages.findByClientMessageIdForUpdate(input.sessionId(), userId,
                    input.clientMessageId());
            BizException.isTrue(winner != null, ResultCode.SYSTEM_ERROR);
            return Result.ok(winner.id);
        }

        // DATETIME 精度到秒，同一秒内的后续消息可能不会改变 last_message_at；0 行受影响不是失败。
        sessions.updateLastMessageAt(input.sessionId(), TimeUtil.now());
        String senderAlias = members.findAlias(input.sessionId(), userId);
        BizException.isTrue(senderAlias != null && !senderAlias.isBlank(), ResultCode.SYSTEM_ERROR);
        Integer receiverId = session.userLowId.equals(userId) ? session.userHighId : session.userLowId;
        String notice = "你收到一条来自 " + senderAlias + " 的新私聊消息，请前往查看。";
        outbox.enqueue("chat:message:" + row.id + ":" + receiverId, receiverId, "chat", "chat_session",
                input.sessionId(), new NotifyOutboxService.Payload("收到新的私聊消息", notice));
        return Result.ok(row.id);
    }

    /** trim 后非空、按 Unicode code point 计数不超过 1000；仅禁止控制字符，不改写或剥离正文。 */
    static String normalizeContent(String raw) {
        BizException.isTrue(raw != null, ResultCode.PARAM_ERROR);
        for (int index = 0; index < raw.length(); ) {
            int codePoint = raw.codePointAt(index);
            if (Character.isISOControl(codePoint) && codePoint != '\t' && codePoint != '\n' && codePoint != '\r') {
                throw new BizException(ResultCode.PARAM_ERROR);
            }
            index += Character.charCount(codePoint);
        }
        String content = raw.strip();
        BizException.isTrue(!content.isEmpty(), ResultCode.PARAM_ERROR);
        BizException.isTrue(content.codePointCount(0, content.length()) <= 1000, ResultCode.PARAM_ERROR);
        return content;
    }
}
