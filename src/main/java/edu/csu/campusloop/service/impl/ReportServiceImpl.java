package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.dto.ReportClaimDto;
import edu.csu.campusloop.dto.ReportHandleDto;
import edu.csu.campusloop.dto.ReportSubmitDto;
import edu.csu.campusloop.entity.ChatMessage;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.entity.Report;
import edu.csu.campusloop.mapper.ChatMemberMapper;
import edu.csu.campusloop.mapper.ChatMessageMapper;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.ReportMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.EvidenceQuery;
import edu.csu.campusloop.query.ReportListQuery;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.service.ReportService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.EvidenceView;
import edu.csu.campusloop.vo.ReportSummary;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;

/**
 * 举报链路实现，对应详细设计第三章「举报提交、核查、处置与证据授权」。
 * 顺序固定为 提交 → 认领 → 授权读证据 → 处置，未认领一律不读证据。
 */
@Service
public class ReportServiceImpl implements ReportService {
    /** report 表的 ck_report_target_type 只接受这四个值。 */
    private static final Set<String> TARGETS = Set.of("item", "demand", "chat_message", "user");
    /** 接口参数写 chat，落库统一成 chat_message，避免同一语义两个值。 */
    private static final Map<String, String> TARGET_ALIASES = Map.of("chat", "chat_message");

    private final ReportMapper reports;
    private final ChatMessageMapper chatMessages;
    private final ChatMemberMapper chatMembers;
    private final ItemMapper items;
    private final DemandMapper demands;
    private final UserMapper users;
    private final SysDictMapper dictionary;
    private final CreditService credit;
    private final NotifyOutboxService outbox;
    private final OperLogService logs;
    private final OwnershipGuard ownership;
    private final JsonUtil json;

    public ReportServiceImpl(ReportMapper reports, ChatMessageMapper chatMessages, ChatMemberMapper chatMembers,
                             ItemMapper items, DemandMapper demands, UserMapper users, SysDictMapper dictionary,
                             CreditService credit, NotifyOutboxService outbox, OperLogService logs,
                             OwnershipGuard ownership, JsonUtil json) {
        this.reports = reports;
        this.chatMessages = chatMessages;
        this.chatMembers = chatMembers;
        this.items = items;
        this.demands = demands;
        this.users = users;
        this.dictionary = dictionary;
        this.credit = credit;
        this.outbox = outbox;
        this.logs = logs;
        this.ownership = ownership;
        this.json = json;
    }

    @Override
    @Idempotent(api = "API-079")
    @Transactional(rollbackFor = Exception.class)
    public Result<ReportSummary> submit(ReportSubmitDto input) {
        var actor = ownership.requireVerifiedStudent();
        String targetType = normalize(input.targetType());
        subjectOf(targetType, input.targetId());
        // 证据只登记消息 ID，不复制会话原文；重复 ID 先去掉，避免同一证据占多份。
        List<Integer> evidenceIds = input.evidenceIds() == null ? List.of() : input.evidenceIds().stream()
                .filter(Objects::nonNull).filter(id -> id > 0).distinct().toList();
        BizException.isTrue(evidenceIds.size() <= 20, ResultCode.PARAM_ERROR);
        if ("chat_message".equals(targetType)) {
            var message = chatMessages.findById(input.targetId());
            BizException.isTrue(message != null && chatMembers.hasMember(message.sessionId, actor.userId()),
                    ResultCode.FORBIDDEN);
            if (evidenceIds.isEmpty()) evidenceIds = List.of(input.targetId());
            BizException.isTrue(chatMessages.findByIds(message.sessionId, evidenceIds).size() == evidenceIds.size(),
                    ResultCode.FORBIDDEN);
        } else {
            for (Integer id : evidenceIds) {
                var evidence = chatMessages.findById(id);
                BizException.isTrue(evidence != null && chatMembers.hasMember(evidence.sessionId, actor.userId()),
                        ResultCode.FORBIDDEN);
            }
        }
        var row = new Report();
        row.reporterId = actor.userId();
        row.targetType = targetType;
        row.targetId = input.targetId();
        row.reason = input.reason().strip();
        row.evidenceJson = evidenceIds.isEmpty() ? null : json.toJson(evidenceIds);
        row.status = Statuses.Report.PENDING.code();
        BizException.isTrue(reports.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        var saved = reports.findById(row.id);
        return Result.ok(summary(saved == null ? row : saved));
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<ReportSummary>> list(ReportListQuery query) {
        ownership.requireAdmin();
        Integer status = query.getStatus();
        BizException.isTrue(status == null || (status >= 0 && status <= 3), ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(reports.countByStatus(status), query,
                () -> reports.findPage(status, PageUtils.offset(query), PageUtils.pageSize(query)).stream()
                        .map(ReportServiceImpl::summary).toList()));
    }

    @Override
    @Idempotent(api = "API-119")
    @Transactional(rollbackFor = Exception.class)
    public Result<ReportSummary> claim(ReportClaimDto input) {
        var actor = UserContext.require();
        ownership.requireAdmin();
        var row = reports.findByIdForUpdate(input.reportId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        // 已认领（包括自己认领过）再次认领一律 2005；同 Idempotency-Key 的重放由幂等切面先行返回。
        BizException.isTrue(row.status != null && row.status == Statuses.Report.PENDING.code(),
                ResultCode.INVALID_STATE);
        BizException.isTrue(reports.claim(row.id, actor.userId()) == 1, ResultCode.INVALID_STATE);
        write("report.claim", row.id, row.status, Statuses.Report.INVESTIGATING.code(), "handler=" + actor.userId());
        row.status = Statuses.Report.INVESTIGATING.code();
        row.handlerId = actor.userId();
        return Result.ok(summary(row));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<List<EvidenceView>> evidence(EvidenceQuery query) {
        BizException.isTrue(query.reportId() != null && query.reportId() > 0, ResultCode.PARAM_ERROR);
        var actor = UserContext.require();
        ownership.requireAdmin();
        var row = reports.findById(query.reportId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        // 先认领后读取：不是当前核查人就是 1003，管理员身份本身不构成读取理由。
        BizException.isTrue(row.handlerId != null && actor.userId().equals(row.handlerId), ResultCode.FORBIDDEN);
        List<Integer> ids = parseEvidence(row.evidenceJson);
        if (ids.isEmpty()) {
            write("report.evidence", row.id, row.status, row.status, "count=0");
            return Result.ok(List.of());
        }
        List<ChatMessage> messages = chatMessages.findByIds(query.sessionId(), ids);
        // 登记的 ID 全查不到，说明证据不存在、已删或不属于所给会话。
        BizException.isTrue(!messages.isEmpty(), ResultCode.NOT_FOUND);
        var views = messages.stream()
                .map(message -> new EvidenceView(message.id, aliasOf(message.sessionId, message.senderId),
                        message.content, message.createdAt))
                .toList();
        write("report.evidence", row.id, row.status, row.status, "count=" + views.size());
        return Result.ok(views);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<ReportSummary> handle(ReportHandleDto input) {
        var actor = UserContext.require();
        ownership.requireAdmin();
        Action action = Action.of(input.action());
        String remark = input.remark() == null ? "" : input.remark().strip();
        // 处置必须留下依据，空白说明等同未填。
        BizException.isTrue(!remark.isEmpty(), ResultCode.PARAM_ERROR);
        var row = reports.findByIdForUpdate(input.reportId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        ownership.requireAssignee(row.handlerId);
        BizException.isTrue(row.status != null && row.status == Statuses.Report.INVESTIGATING.code(),
                ResultCode.INVALID_STATE);
        // 判不成立时目标可能已下架或删除，不追溯责任主体。
        Integer subjectId = action == Action.DISMISS ? null : subjectOf(row.targetType, row.targetId);
        switch (action) {
            case OFF_SHELF -> offShelfTarget(row, remark);
            case DEDUCT -> deduct(row, subjectId, remark);
            case BAN -> ban(subjectId);
            case RESTRICT -> {
                // 现有 user 表没有「限制发布」列，此动作只落在 report.action，不产生状态副作用。
                // 信用分低于 60 的发布限制由 ItemStateService 独立判定，这里不重复实现。
            }
            case DISMISS -> {
                // 判不成立不改动任何业务实体。
            }
        }
        int next = action.verdict();
        BizException.isTrue(reports.handle(row.id, actor.userId(), next, action.code(), remark) == 1,
                ResultCode.INVALID_STATE);
        write("report.handle", row.id, row.status, next,
                "action=" + action.code() + ", target=" + row.targetType + ":" + row.targetId
                        + (subjectId == null ? "" : ", subject=" + subjectId));
        notifyHandled(row, subjectId, action);
        row.status = next;
        row.action = action.code();
        row.result = remark;
        row.handledAt = TimeUtil.now();
        return Result.ok(summary(row));
    }

    private String normalize(String raw) {
        String type = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        type = TARGET_ALIASES.getOrDefault(type, type);
        BizException.isTrue(TARGETS.contains(type), ResultCode.PARAM_ERROR);
        return type;
    }

    /** 校验被举报目标存在，并返回承担责任的主体（物品持有者、求物发起人、消息发送者或用户本人）。 */
    private Integer subjectOf(String targetType, Integer targetId) {
        return switch (targetType) {
            case "item" -> {
                var item = items.findById(targetId);
                BizException.isTrue(item != null, ResultCode.NOT_FOUND);
                yield item.ownerId;
            }
            case "demand" -> {
                var demand = demands.findById(targetId);
                BizException.isTrue(demand != null, ResultCode.NOT_FOUND);
                yield demand.userId;
            }
            case "chat_message" -> {
                var message = chatMessages.findById(targetId);
                BizException.isTrue(message != null, ResultCode.NOT_FOUND);
                yield message.senderId;
            }
            case "user" -> {
                var user = users.findById(targetId);
                BizException.isTrue(user != null, ResultCode.NOT_FOUND);
                yield user.id;
            }
            default -> throw new BizException(ResultCode.PARAM_ERROR);
        };
    }

    private void offShelfTarget(Report row, String remark) {
        // 只有物品支持「下架」；求物、会话、账号的处置走扣分或封禁。
        BizException.isTrue("item".equals(row.targetType), ResultCode.INVALID_STATE);
        var item = items.findForUpdate(row.targetId);
        BizException.isTrue(item != null, ResultCode.NOT_FOUND);
        int live = Statuses.Item.LIVE.code();
        // 已锁定（流转中）或已下架的物品不能再被下架，交回业务流程处理。
        BizException.isTrue(item.status == live && item.lockType == null && item.lockRefId == null,
                ResultCode.INVALID_STATE);
        BizException.isTrue(items.transitionUnreserved(item.id, live, Statuses.Item.OFF_SHELF.code(), remark) == 1,
                ResultCode.INVALID_STATE);
    }

    private void deduct(Report row, Integer subjectId, String reason) {
        // 分值取字典 credit_rule.report_valid，事件键与详细设计一致：report:{reportId}:{userId}。
        var rule = dictionary.findEnabled("credit_rule", "report_valid");
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        credit.apply(new CreditEvent("report:" + row.id + ":" + subjectId, subjectId, "report_valid",
                delta.intValue(), "report", row.id, reason));
    }

    private void ban(Integer subjectId) {
        BizException.isTrue(!subjectId.equals(UserContext.require().userId()), ResultCode.INVALID_STATE);
        BizException.isTrue(users.updateStatus(subjectId, Statuses.User.DISABLED.code()) == 1,
                ResultCode.NOT_FOUND);
    }

    private void notifyHandled(Report row, Integer subjectId, Action action) {
        String target = row.targetType + ":" + row.targetId;
        outbox.enqueue("report:handle:" + row.id + ":" + row.reporterId, row.reporterId, "report", "report", row.id,
                new NotifyOutboxService.Payload("举报已处理",
                        clamp("你提交的举报（" + target + "）已核实处理：" + action.label() + "。", 500)));
        if (subjectId != null && !subjectId.equals(row.reporterId)) {
            outbox.enqueue("report:handle:" + row.id + ":" + subjectId, subjectId, "report", "report", row.id,
                    new NotifyOutboxService.Payload("账号处置通知",
                            clamp("你因" + target + "被举报，经核实：" + action.label() + "。", 500)));
        }
    }

    private String aliasOf(Integer sessionId, Integer senderId) {
        String alias = chatMembers.findAlias(sessionId, senderId);
        if (alias != null && !alias.isBlank()) {
            return alias;
        }
        var sender = users.findById(senderId);
        return sender == null ? null : sender.publicAlias;
    }

    private List<Integer> parseEvidence(String evidenceJson) {
        if (evidenceJson == null || evidenceJson.isBlank()) {
            return List.of();
        }
        Integer[] ids = json.parse(evidenceJson, Integer[].class);
        return ids == null ? List.of() : Arrays.stream(ids).filter(Objects::nonNull).toList();
    }

    private static ReportSummary summary(Report row) {
        return new ReportSummary(row.id, row.targetType, row.targetId, row.reason, row.status,
                row.handlerId != null, row.createdAt);
    }

    private void write(String operation, Integer reportId, Integer before, Integer after, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "report";
        log.bizId = reportId;
        String summary = "before=" + before + ", after=" + after;
        if (detail != null && !detail.isBlank()) {
            summary = summary + ", " + detail;
        }
        log.summary = clamp(summary, 1000);
        log.resultCode = ResultCode.SUCCESS.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank() ? UUID.randomUUID().toString() : clamp(requestId, 64);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }

    /**
     * 处置动作。详细设计只给了中文语义（下架/扣分/限制/封禁），未规定传输值，
     * 这里用与项目其他枚举一致的英文短码，另加 dismiss 表示举报不成立。
     */
    private enum Action {
        OFF_SHELF("off_shelf", "已下架被举报物品", 2),
        DEDUCT("deduct", "已按规则扣减信用分", 2),
        RESTRICT("restrict", "已记录限制发布", 2),
        BAN("ban", "已封禁账号", 2),
        DISMISS("dismiss", "举报不成立", 3);

        private final String code;
        private final String label;
        private final int verdict;

        Action(String code, String label, int verdict) {
            this.code = code;
            this.label = label;
            this.verdict = verdict;
        }

        String code() {
            return code;
        }

        String label() {
            return label;
        }

        int verdict() {
            return verdict;
        }

        static Action of(String raw) {
            String key = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
            for (Action action : values()) {
                if (action.code.equals(key)) {
                    return action;
                }
            }
            throw new BizException(ResultCode.PARAM_ERROR);
        }
    }
}
