package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ChatBlockDto;
import edu.csu.campusloop.dto.ChatOpenDto;
import edu.csu.campusloop.dto.ChatReadDto;
import edu.csu.campusloop.dto.ChatSendDto;
import edu.csu.campusloop.entity.ChatMember;
import edu.csu.campusloop.entity.ChatMessage;
import edu.csu.campusloop.entity.ChatSession;
import edu.csu.campusloop.mapper.ChatBlockMapper;
import edu.csu.campusloop.mapper.ChatMemberMapper;
import edu.csu.campusloop.mapper.ChatMessageMapper;
import edu.csu.campusloop.mapper.ChatSessionMapper;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.ChatListQuery;
import edu.csu.campusloop.query.ChatMessageQuery;
import edu.csu.campusloop.service.ChatService;
import edu.csu.campusloop.util.AliasGen;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.ChatMessageView;
import edu.csu.campusloop.vo.ChatMessages;
import edu.csu.campusloop.vo.ChatSummary;
import edu.csu.campusloop.vo.ChatView;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatServiceImpl implements ChatService {
    private static final int SESSION_OPEN = Statuses.ChatSession.OPEN.code();
    private static final int CHAT_RATE_LIMIT = 20;

    private final ChatSessionMapper sessions;
    private final ChatMemberMapper members;
    private final ChatMessageMapper messages;
    private final ChatBlockMapper blocks;
    private final ItemMapper items;
    private final DemandMapper demands;
    private final UserMapper users;
    private final OwnershipGuard ownership;
    private final CacheService cache;
    private final ChatSendTxService sendTx;

    public ChatServiceImpl(ChatSessionMapper sessions, ChatMemberMapper members, ChatMessageMapper messages,
                           ChatBlockMapper blocks, ItemMapper items, DemandMapper demands, UserMapper users,
                           OwnershipGuard ownership, CacheService cache, ChatSendTxService sendTx) {
        this.sessions = sessions;
        this.members = members;
        this.messages = messages;
        this.blocks = blocks;
        this.items = items;
        this.demands = demands;
        this.users = users;
        this.ownership = ownership;
        this.cache = cache;
        this.sendTx = sendTx;
    }

    /** API-095：非本人可对同一可用上下文按规范化 ID 顺序创建或复用唯一会话。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ChatView> open(ChatOpenDto input) {
        var user = ownership.requireVerifiedStudent();
        Integer me = user.userId();
        String contextType = input.contextType();
        BizException.isTrue("item".equals(contextType) || "demand".equals(contextType), ResultCode.PARAM_ERROR);

        Integer peerId;
        if ("item".equals(contextType)) {
            var item = items.findById(input.contextId());
            BizException.isTrue(item != null, ResultCode.NOT_FOUND);
            BizException.isTrue(!me.equals(item.ownerId), ResultCode.SELF_ACTION);
            BizException.isTrue(item.status != null && item.status == Statuses.Item.LIVE.code(),
                    ResultCode.NOT_FOUND);
            peerId = item.ownerId;
        } else {
            var demand = demands.findById(input.contextId());
            BizException.isTrue(demand != null, ResultCode.NOT_FOUND);
            BizException.isTrue(!me.equals(demand.userId), ResultCode.SELF_ACTION);
            BizException.isTrue(demand.status != null && demand.status == Statuses.Demand.OPEN.code()
                    && demand.deadline != null && demand.deadline.isAfter(TimeUtil.now()), ResultCode.NOT_FOUND);
            peerId = demand.userId;
        }

        int low = Math.min(me, peerId);
        int high = Math.max(me, peerId);
        ChatSession existing = sessions.findByPair(contextType, input.contextId(), low, high);
        if (existing != null) {
            return Result.ok(view(existing.id, me));
        }

        var newSession = new ChatSession();
        newSession.contextType = contextType;
        newSession.contextId = input.contextId();
        newSession.userLowId = low;
        newSession.userHighId = high;
        newSession.status = SESSION_OPEN;
        newSession.lastMessageAt = null;
        try {
            BizException.isTrue(sessions.insert(newSession) == 1 && newSession.id != null,
                    ResultCode.SYSTEM_ERROR);
        } catch (DuplicateKeyException duplicate) {
            ChatSession winner = sessions.findByPairForUpdate(contextType, input.contextId(), low, high);
            BizException.isTrue(winner != null, ResultCode.SYSTEM_ERROR);
            ChatView view = sessions.findViewByIdForShare(winner.id, me);
            BizException.isTrue(view != null, ResultCode.SYSTEM_ERROR);
            return Result.ok(view);
        }

        String lowAlias = AliasGen.chatAlias(newSession.id, low);
        String highAlias = AliasGen.chatAlias(newSession.id, high);
        while (lowAlias.equals(highAlias)) {
            highAlias = AliasGen.chatAlias(newSession.id, high);
        }
        addMember(newSession.id, low, lowAlias);
        addMember(newSession.id, high, highAlias);
        return Result.ok(view(newSession.id, me));
    }

    /** API-096：只返回当前用户参与的会话；关闭、屏蔽和历史上下文不隐藏会话。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<ChatSummary>> list(ChatListQuery query) {
        var user = UserContext.require();
        ChatListQuery filters = query == null ? new ChatListQuery() : query;
        long total = sessions.countMine(user.userId());
        return Result.ok(PageUtils.load(total, filters, () -> sessions.findMine(user.userId(),
                PageUtils.offset(filters), PageUtils.pageSize(filters))));
    }

    /** API-097：按 id 严格大于 afterMessageId 的正向游标读取。 */
    @Override
    @Transactional(readOnly = true)
    public Result<ChatMessages> messages(ChatMessageQuery query) {
        BizException.isTrue(query != null && query.sessionId() != null && query.sessionId() > 0,
                ResultCode.PARAM_ERROR);
        BizException.isTrue(query.afterMessageId() == null || query.afterMessageId() > 0,
                ResultCode.PARAM_ERROR);
        var user = UserContext.require();
        ownership.requireChatMember(query.sessionId());
        ChatSession session = requireSession(query.sessionId());
        requireAvailable(session);

        int pageSize = messagePageSize(query.pageSize());
        List<ChatMessageView> rows = messages.findAfter(query.sessionId(), query.afterMessageId(), pageSize + 1);
        boolean hasMore = rows.size() > pageSize;
        List<ChatMessageView> page = hasMore ? List.copyOf(rows.subList(0, pageSize)) : rows;
        Integer next = page.isEmpty() ? query.afterMessageId() : page.get(page.size() - 1).messageId();
        return Result.ok(new ChatMessages(page, next, hasMore));
    }

    /** API-098 非事务编排：去重、状态/屏蔽和限流在事务外，事务核心由 ChatSendTxService 承担。 */
    @Override
    public Result<ChatMessageView> send(ChatSendDto input) {
        var user = UserContext.require();
        Integer me = user.userId();
        ownership.requireChatMember(input.sessionId());
        ChatSendTxService.normalizeContent(input.content());

        ChatMessage existing = messages.findByClientMessageId(input.sessionId(), me, input.clientMessageId());
        if (existing != null) {
            return Result.ok(messageView(existing.id));
        }

        ChatSession session = requireSession(input.sessionId());
        requireAvailable(session);
        var now = TimeUtil.now();
        long minute = now.toEpochSecond(ZoneOffset.ofHours(8)) / 60;
        long count = cache.incrWithTtl(RedisKeys.chatRate(me, minute), RedisKeys.CHAT_RATE_TTL);
        if (count == -1) {
            BizException.isTrue(messages.countRecentBySender(me, now.minusMinutes(1)) < CHAT_RATE_LIMIT,
                    ResultCode.TOO_FREQUENT);
        } else {
            BizException.isTrue(count <= CHAT_RATE_LIMIT, ResultCode.TOO_FREQUENT);
        }

        Result<Integer> sent = sendTx.send(input);
        BizException.isTrue(sent != null && sent.data() != null, ResultCode.SYSTEM_ERROR);
        return Result.ok(messageView(sent.data()));
    }

    /** API-099：只推进 last_read_message_id，已相等或更靠前时返回 true。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> markRead(ChatReadDto input) {
        var user = UserContext.require();
        ownership.requireChatMember(input.sessionId());
        ChatSession session = requireSession(input.sessionId());
        requireAvailable(session);
        ChatMessage target = messages.findById(input.lastReadMessageId());
        BizException.isTrue(target != null && input.sessionId().equals(target.sessionId),
                ResultCode.PARAM_ERROR);
        members.updateLastRead(input.sessionId(), user.userId(), input.lastReadMessageId());
        return Result.ok(true);
    }

    /** API-100：按用户对 upsert 屏蔽，重复 block/unblock 也返回 true。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> block(ChatBlockDto input) {
        var user = UserContext.require();
        Integer me = user.userId();
        BizException.isTrue(input.sessionId() != null || input.blockedUserId() != null,
                ResultCode.PARAM_ERROR);
        String action = input.action() == null ? "" : input.action().strip().toLowerCase(Locale.ROOT);
        BizException.isTrue("block".equals(action) || "unblock".equals(action), ResultCode.PARAM_ERROR);

        Integer peerId;
        if (input.sessionId() != null) {
            ownership.requireChatMember(input.sessionId());
            ChatSession session = requireSession(input.sessionId());
            BizException.isTrue(session.status != null && session.status == SESSION_OPEN,
                    ResultCode.CHAT_CLOSED);
            peerId = session.userLowId.equals(me) ? session.userHighId : session.userLowId;
            if (input.blockedUserId() != null) {
                BizException.isTrue(input.blockedUserId().equals(peerId), ResultCode.PARAM_ERROR);
            }
        } else {
            peerId = input.blockedUserId();
            var target = users.findById(peerId);
            BizException.isTrue(target != null, ResultCode.NOT_FOUND);
            BizException.isTrue(!me.equals(peerId), ResultCode.SELF_ACTION);
        }
        int status = "block".equals(action) ? Statuses.ChatBlock.BLOCKED.code()
                : Statuses.ChatBlock.UNBLOCKED.code();
        blocks.upsert(me, peerId, status);
        return Result.ok(true);
    }

    private ChatSession requireSession(Integer sessionId) {
        ChatSession session = sessions.findById(sessionId);
        BizException.isTrue(session != null, ResultCode.FORBIDDEN);
        return session;
    }

    private void requireAvailable(ChatSession session) {
        BizException.isTrue(session.status != null && session.status == SESSION_OPEN,
                ResultCode.CHAT_CLOSED);
        BizException.isTrue(!blocks.existsActiveBetween(session.userLowId, session.userHighId),
                ResultCode.CHAT_CLOSED);
    }

    private void addMember(Integer sessionId, Integer userId, String alias) {
        var member = new ChatMember();
        member.sessionId = sessionId;
        member.userId = userId;
        member.alias = alias;
        member.lastReadMessageId = null;
        BizException.isTrue(members.insert(member) == 1, ResultCode.SYSTEM_ERROR);
    }

    private ChatView view(Integer sessionId, Integer userId) {
        ChatView view = sessions.findViewById(sessionId, userId);
        BizException.isTrue(view != null, ResultCode.SYSTEM_ERROR);
        return view;
    }

    private ChatMessageView messageView(Integer messageId) {
        ChatMessageView view = messages.findViewById(messageId);
        BizException.isTrue(view != null, ResultCode.SYSTEM_ERROR);
        return view;
    }

    private static int messagePageSize(Integer requested) {
        if (requested == null || requested < 1) {
            return PageUtils.DEFAULT_PAGE_SIZE;
        }
        return Math.min(requested, PageUtils.MAX_PAGE_SIZE);
    }
}
