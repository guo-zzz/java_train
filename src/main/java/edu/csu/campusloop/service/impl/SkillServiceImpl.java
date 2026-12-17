package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.SkillIdDto;
import edu.csu.campusloop.dto.SkillPublishDto;
import edu.csu.campusloop.dto.SkillUpdateDto;
import edu.csu.campusloop.entity.Skill;
import edu.csu.campusloop.mapper.SkillMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.SkillQuery;
import edu.csu.campusloop.service.SkillService;
import edu.csu.campusloop.vo.SkillDetail;
import edu.csu.campusloop.vo.SkillSummary;
import edu.csu.campusloop.vo.SkillView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillServiceImpl implements SkillService {
    private static final int OPEN = Statuses.Skill.OPEN.code();
    private static final int CLOSED = Statuses.Skill.CLOSED.code();
    private static final int OFFER = Statuses.SkillType.OFFER.code();
    private static final int NEED = Statuses.SkillType.NEED.code();
    private static final int OPEN_LIMIT = 3;
    private static final int MIN_CREDIT_SCORE = 60;

    private final SkillMapper skills;
    private final UserMapper users;
    private final OwnershipGuard ownership;

    public SkillServiceImpl(SkillMapper skills, UserMapper users, OwnershipGuard ownership) {
        this.skills = skills;
        this.users = users;
        this.ownership = ownership;
    }

    /** API-016：发布技能。先锁发布者 user 行再计数，承担每类开放技能 3 条上限的串行化。 */
    @Override
    @Idempotent(api = "API-016")
    @AuditLog(operation = "skill.publish", bizType = "skill")
    @Transactional(rollbackFor = Exception.class)
    public Result<SkillView> publish(SkillPublishDto input) {
        var user = ownership.requireVerifiedStudent();
        int skillType = requireSkillType(input.skillType());
        String name = requireName(input.name());
        var publisher = users.findPublisherForUpdate(user.userId());
        BizException.isTrue(publisher != null, ResultCode.NOT_LOGIN);
        requireCredit(publisher.creditScore);
        BizException.isTrue(skills.countOpen(user.userId(), skillType) < OPEN_LIMIT,
                ResultCode.SKILL_LIMIT);
        var row = new Skill();
        row.userId = user.userId();
        row.name = name;
        row.skillType = skillType;
        row.proficiency = optional(input.proficiency());
        row.description = optional(input.description());
        row.status = OPEN;
        BizException.isTrue(skills.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        AuditContext.change(row.id, null, OPEN, null);
        return Result.ok(view(row));
    }

    /** API-017：只读开放技能，筛选条件与 countPublic 共用，公开访问。 */
    @Override
    @Transactional(readOnly = true)
    public Result<Page<SkillSummary>> list(SkillQuery query) {
        SkillQuery filters = query == null ? new SkillQuery() : query;
        requireOptionalSkillType(filters.getSkillType());
        filters.setKeyword(optional(filters.getKeyword()));
        BizException.isTrue(filters.getScope() == null || "mine".equals(filters.getScope()), ResultCode.PARAM_ERROR);
        filters.restrictTo("mine".equals(filters.getScope()) ? UserContext.require().userId() : null);
        filters.setProficiency(optional(filters.getProficiency()));
        return Result.ok(PageUtils.load(skills.countPublic(filters), filters,
                () -> skills.findPublic(UserContext.current() == null ? null : UserContext.current().userId(), filters, PageUtils.offset(filters), PageUtils.pageSize(filters))));
    }

    /** API-018：开放技能可查；已关闭技能仅本人可见。互补说明按最小可核对口径生成。 */
    @Override
    @Transactional(readOnly = true)
    public Result<SkillDetail> detail(SkillIdDto input) {
        var viewer = UserContext.require();
        var skill = skills.findById(input.skillId());
        BizException.isTrue(skill != null, ResultCode.NOT_FOUND);
        boolean owner = viewer.userId().equals(skill.userId);
        BizException.isTrue(skill.status != null && (skill.status == OPEN || owner), ResultCode.NOT_FOUND);
        String hint = owner ? null : complementHint(skill, viewer.userId());
        return Result.ok(new SkillDetail(skill.id, skill.name, skill.skillType, skill.proficiency,
                skill.description, skill.status, aliasOf(skill.userId), hint));
    }

    /** API-068：更新、重开或关闭。关闭态只允许重开，重开校验信用与同类开放数量上限。 */
    @Override
    @Idempotent(api = "API-068")
    @AuditLog(operation = "skill.update", bizType = "skill")
    @Transactional(rollbackFor = Exception.class)
    public Result<SkillView> update(SkillUpdateDto input) {
        var user = ownership.requireVerifiedStudent();
        Integer askedStatus = input.status();
        BizException.isTrue(askedStatus == null || askedStatus == CLOSED || askedStatus == OPEN,
                ResultCode.PARAM_ERROR);
        boolean empty = input.name() == null && input.proficiency() == null
                && input.description() == null && askedStatus == null;
        BizException.isTrue(!empty, ResultCode.PARAM_ERROR);
        String submittedName = input.name() == null ? null : requireName(input.name());

        var current = skills.findForUpdate(input.skillId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(current.userId), ResultCode.FORBIDDEN);
        if (current.status == null) {
            throw new BizException(ResultCode.INVALID_STATE);
        }
        int nextStatus;
        if (current.status == OPEN) {
            nextStatus = askedStatus == null ? OPEN : askedStatus;
        } else if (current.status == CLOSED) {
            BizException.isTrue(askedStatus != null && askedStatus == OPEN, ResultCode.INVALID_STATE);
            var publisher = users.findPublisherForUpdate(user.userId());
            BizException.isTrue(publisher != null, ResultCode.NOT_LOGIN);
            requireCredit(publisher.creditScore);
            BizException.isTrue(skills.countOpen(user.userId(), current.skillType) < OPEN_LIMIT,
                    ResultCode.SKILL_LIMIT);
            nextStatus = OPEN;
        } else {
            throw new BizException(ResultCode.INVALID_STATE);
        }
        var row = new Skill();
        row.id = current.id;
        row.userId = current.userId;
        row.skillType = current.skillType;
        row.name = submittedName == null ? current.name : submittedName;
        row.proficiency = input.proficiency() == null ? current.proficiency : optional(input.proficiency());
        row.description = input.description() == null ? current.description : optional(input.description());
        row.status = nextStatus;
        BizException.isTrue(skills.update(row, current.status) == 1, ResultCode.INVALID_STATE);
        AuditContext.change(current.id, current.status, nextStatus, null);
        return Result.ok(view(row));
    }

    /** API-069：只校验本人与当前开放状态，只改 status，不触动任何历史邀约。 */
    @Override
    @Idempotent(api = "API-069")
    @AuditLog(operation = "skill.close", bizType = "skill")
    @Transactional(rollbackFor = Exception.class)
    public Result<SkillView> close(SkillIdDto input) {
        var user = UserContext.require();
        var current = skills.findForUpdate(input.skillId());
        BizException.isTrue(current != null, ResultCode.NOT_FOUND);
        BizException.isTrue(user.userId().equals(current.userId), ResultCode.FORBIDDEN);
        BizException.isTrue(current.status != null && current.status == OPEN, ResultCode.INVALID_STATE);
        BizException.isTrue(skills.close(current.id, current.userId) == 1, ResultCode.INVALID_STATE);
        AuditContext.change(current.id, current.status, CLOSED, null);
        current.status = CLOSED;
        return Result.ok(view(current));
    }

    private String complementHint(Skill skill, Integer viewerId) {
        String name = skill.name == null ? "" : skill.name.strip();
        if (name.isEmpty()) {
            return null;
        }
        if (skill.skillType != null && skill.skillType == OFFER
                && skills.existsReverseOpen(viewerId, name, NEED)) {
            return "对方提供的「" + name + "」正是你需要的";
        }
        if (skill.skillType != null && skill.skillType == NEED
                && skills.existsReverseOpen(viewerId, name, OFFER)) {
            return "你提供的「" + name + "」正是对方需要的";
        }
        return null;
    }

    private String aliasOf(Integer userId) {
        var publisher = users.findById(userId);
        return publisher == null ? null : publisher.publicAlias;
    }

    private SkillView view(Skill row) {
        return new SkillView(row.id, row.name, row.skillType, row.proficiency, row.description, row.status,
                aliasOf(row.userId));
    }

    private static int requireSkillType(Integer skillType) {
        BizException.isTrue(skillType != null && (skillType == OFFER || skillType == NEED),
                ResultCode.PARAM_ERROR);
        return skillType;
    }

    private static void requireOptionalSkillType(Integer skillType) {
        BizException.isTrue(skillType == null || skillType == OFFER || skillType == NEED,
                ResultCode.PARAM_ERROR);
    }

    private static String requireName(String value) {
        String name = value == null ? "" : value.strip();
        BizException.isTrue(!name.isEmpty() && name.length() <= 60, ResultCode.PARAM_ERROR);
        return name;
    }

    private static void requireCredit(Integer creditScore) {
        BizException.isTrue(creditScore != null && creditScore >= MIN_CREDIT_SCORE,
                ResultCode.CREDIT_RESTRICTED);
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
