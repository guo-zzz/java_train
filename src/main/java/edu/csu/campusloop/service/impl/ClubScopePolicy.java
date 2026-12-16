package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.config.JobSettings;
import edu.csu.campusloop.entity.Club;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.util.HashUtil;
import org.springframework.stereotype.Service;

/**
 * 社团接收范围的可执行口径。club.accept_scope 是面向用户的可读说明，不足以做稳定判断；
 * 部署时由管理员确认当前说明文本的 SHA-256 与允许分类（含启用子分类），登记在
 * campus-loop.jobs.departure-scopes.<clubId>。直接快捐与离校到期转捐共用这一份策略，
 * 说明被改动后旧配置立即失效，必须重新确认，避免按过期范围自动接收。
 */
@Service
public class ClubScopePolicy {
    private final JobSettings settings;
    private final CategoryMapper categories;

    public ClubScopePolicy(JobSettings settings, CategoryMapper categories) {
        this.settings = settings;
        this.categories = categories;
    }

    public boolean accepts(Club club, Integer categoryId) {
        if (club == null || club.id == null || club.acceptScope == null || categoryId == null
                || club.status == null || club.status != Statuses.Club.RECEIVING.code()) {
            return false;
        }
        var policy = settings.departureScopes().get(club.id);
        if (policy == null || policy.scopeSha256() == null
                || !HashUtil.sha256(club.acceptScope).equalsIgnoreCase(policy.scopeSha256())) {
            return false;
        }
        var category = categories.findById(categoryId);
        return category != null && category.status != null
                && category.status == Statuses.Category.ENABLED.code()
                && (policy.categoryIds().contains(categoryId)
                || category.parentId != null && policy.categoryIds().contains(category.parentId));
    }

    public void requireAccepts(Club club, Integer categoryId) {
        BizException.isTrue(accepts(club, categoryId), ResultCode.CLUB_UNAVAILABLE);
    }
}
