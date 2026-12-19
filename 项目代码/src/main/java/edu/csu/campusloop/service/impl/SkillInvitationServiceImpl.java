package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.NotifyOutboxService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.CreditEvent;
import edu.csu.campusloop.dto.InviteFinishDto;
import edu.csu.campusloop.dto.InviteRespondDto;
import edu.csu.campusloop.dto.SkillInviteDto;
import edu.csu.campusloop.entity.SkillInvitation;
import edu.csu.campusloop.mapper.SkillInvitationMapper;
import edu.csu.campusloop.mapper.SkillMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.InvitationListQuery;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.service.SkillInvitationService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.InvitationView;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class SkillInvitationServiceImpl implements SkillInvitationService {
    private static final int PENDING = Statuses.Invitation.PENDING.code();
    private static final int ACCEPTED = Statuses.Invitation.ACCEPTED.code();
    private static final int COMPLETE = Statuses.Invitation.COMPLETE.code();
    private static final int REJECTED = Statuses.Invitation.REJECTED.code();
    private static final int CANCELLED = Statuses.Invitation.CANCELLED.code();
    private static final int SKILL_OPEN = Statuses.Skill.OPEN.code();
    private static final String COMPLETION_RULE = "complete";
    private static final String INVITE_NOTICE = "你收到一条技能交换邀约，请前往我的邀约查看。";

    private final SkillInvitationMapper invitations;
    private final SkillMapper skills;
    private final OwnershipGuard ownership;
    private final NotifyOutboxService outbox;
    private final CreditService credit;
    private final SysDictMapper dictionary;
    private final JsonUtil json;

    public SkillInvitationServiceImpl(SkillInvitationMapper invitations, SkillMapper skills,
                                      OwnershipGuard ownership, NotifyOutboxService outbox,
                                      CreditService credit, SysDictMapper dictionary, JsonUtil json) {
        this.invitations = invitations;
        this.skills = skills;
        this.ownership = ownership;
        this.outbox = outbox;
        this.credit = credit;
        this.dictionary = dictionary;
        this.json = json;
    }

    /** API-019：发起邀约、写通知、返回邀约视图。 */
    @Override
    @Idempotent(api = "API-019")
    @AuditLog(operation = "skill.invite", bizType = "skill_invitation")
    @Transactional(rollbackFor = Exception.class)
    public Result<InvitationView> invite(SkillInviteDto input) {
        var user = ownership.requireVerifiedStudent();
        var target = skills.findById(input.targetSkillId());
        BizException.isTrue(target != null, ResultCode.INVALID_STATE);
        BizException.isTrue(!user.userId().equals(target.userId), ResultCode.SELF_ACTION);
        BizException.isTrue(target.status != null && target.status == SKILL_OPEN, ResultCode.INVALID_STATE);
        if (input.toUserId() != null) {
            BizException.isTrue(input.toUserId().equals(target.userId), ResultCode.PARAM_ERROR);
        }
        var offer = skills.findById(input.offerSkillId());
        BizException.isTrue(offer != null && user.userId().equals(offer.userId)
                && offer.status != null && offer.status == SKILL_OPEN, ResultCode.INVALID_STATE);

        var row = new SkillInvitation();
        row.fromUserId = user.userId();
        row.toUserId = target.userId;
        row.offerSkillId = offer.id;
        row.targetSkillId = target.id;
        row.status = PENDING;
        row.fromFinished = 0;
        row.toFinished = 0;
        BizException.isTrue(invitations.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        outbox.enqueue("skill:invite:" + row.id + ":" + row.toUserId, row.toUserId, "skill",
                "skill_invitation", row.id,
                new NotifyOutboxService.Payload("收到技能邀约", invitationNotice(input.message())));
        AuditContext.change(row.id, null, PENDING, null);
        return Result.ok(view(row.id, user.userId()));
    }

    /** API-070：仅返回当前用户相关的邀约，按 role 与可选 status 分页。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<InvitationView>> list(InvitationListQuery query) {
        var user = UserContext.require();
        InvitationListQuery filters = query == null ? new InvitationListQuery() : query;
        String role = filters.getRole() == null ? "" : filters.getRole().strip().toLowerCase(Locale.ROOT);
        BizException.isTrue("from".equals(role) || "to".equals(role), ResultCode.PARAM_ERROR);
        Integer status = filters.getStatus();
        BizException.isTrue(status == null || status >= PENDING && status <= CANCELLED,
                ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(invitations.countList(user.userId(), role, status), filters,
                () -> invitations.findList(user.userId(), role, status,
                        PageUtils.offset(filters), PageUtils.pageSize(filters))));
    }

    /** API-071：被邀约者接受/拒绝，发起者撤销；状态迁移必须从 PENDING 出发。 */
    @Override
    @Idempotent(api = "API-071")
    @AuditLog(operation = "skill.invite.respond", bizType = "skill_invitation")
    @Transactional(rollbackFor = Exception.class)
    public Result<InvitationView> respond(InviteRespondDto input) {
        var user = ownership.requireVerifiedStudent();
        String action = requireAction(input.action());
        var row = invitations.findForUpdate(input.invitationId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        int next;
        if ("accept".equals(action) || "reject".equals(action)) {
            BizException.isTrue(user.userId().equals(row.toUserId), ResultCode.FORBIDDEN);
            next = "accept".equals(action) ? ACCEPTED : REJECTED;
        } else {
            BizException.isTrue(user.userId().equals(row.fromUserId), ResultCode.FORBIDDEN);
            next = CANCELLED;
        }
        BizException.isTrue(row.status != null && row.status == PENDING, ResultCode.INVALID_STATE);
        BizException.isTrue(invitations.updateStatus(row.id, PENDING, next) == 1, ResultCode.INVALID_STATE);
        AuditContext.change(row.id, row.status, next, null);
        return Result.ok(view(row.id, user.userId()));
    }

    /** API-072：双方各自确认，双方都确认后完成并各记一次完成积分。 */
    @Override
    @Idempotent(api = "API-072")
    @AuditLog(operation = "skill.invite.finish", bizType = "skill_invitation")
    @Transactional(rollbackFor = Exception.class)
    public Result<InvitationView> finish(InviteFinishDto input) {
        var user = ownership.requireVerifiedStudent();
        var row = invitations.findForUpdate(input.invitationId());
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        ownership.requireParticipant(row.fromUserId, row.toUserId);
        BizException.isTrue(row.status != null && row.status == ACCEPTED, ResultCode.INVALID_STATE);
        boolean fromParty = user.userId().equals(row.fromUserId);
        if (!finished(fromParty ? row.fromFinished : row.toFinished)) {
            BizException.isTrue(invitations.finishParty(row.id, fromParty) == 1, ResultCode.INVALID_STATE);
            if (fromParty) {
                row.fromFinished = 1;
            } else {
                row.toFinished = 1;
            }
        }
        if (!finished(row.fromFinished) || !finished(row.toFinished)) {
            AuditContext.change(row.id, row.status, row.status, null);
            return Result.ok(view(row.id, user.userId()));
        }
        var now = TimeUtil.now();
        BizException.isTrue(invitations.complete(row.id, now) == 1, ResultCode.INVALID_STATE);
        awardCompletion(row);
        AuditContext.change(row.id, ACCEPTED, COMPLETE, null);
        return Result.ok(view(row.id, user.userId()));
    }

    private InvitationView view(Integer invitationId, Integer viewerId) {
        var view = invitations.findViewById(invitationId, viewerId);
        BizException.isTrue(view != null, ResultCode.SYSTEM_ERROR);
        return view;
    }

    private void awardCompletion(SkillInvitation row) {
        var rule = dictionary.findEnabled("credit_rule", COMPLETION_RULE);
        BizException.isTrue(rule != null && rule.valueJson != null, ResultCode.SYSTEM_ERROR);
        JsonNode delta = json.parse(rule.valueJson, JsonNode.class).get("delta");
        BizException.isTrue(delta != null && delta.isInt(), ResultCode.SYSTEM_ERROR);
        int amount = delta.intValue();
        for (Integer participant : new TreeSet<>(List.of(row.fromUserId, row.toUserId))) {
            credit.apply(new CreditEvent("credit:skill:" + row.id + ":" + participant, participant,
                    COMPLETION_RULE, amount, "finish", row.id, "完成技能交换"));
        }
    }

    private static String requireAction(String raw) {
        String action = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        BizException.isTrue("accept".equals(action) || "reject".equals(action) || "cancel".equals(action),
                ResultCode.PARAM_ERROR);
        return action;
    }

    private static boolean finished(Integer flag) {
        return flag != null && flag == 1;
    }

    private static String invitationNotice(String rawMessage) {
        String message = rawMessage == null || rawMessage.isBlank() ? null : rawMessage.strip();
        return message == null ? INVITE_NOTICE : INVITE_NOTICE + "留言：" + message;
    }
}
