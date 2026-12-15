package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.mapper.CreditLogMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.vo.CreditLogView;
import edu.csu.campusloop.vo.ProfileView;
import org.springframework.stereotype.Service;

@Service
public class ProfileServiceImpl implements ProfileService {
    private final UserMapper users;
    private final CreditLogMapper credits;

    public ProfileServiceImpl(UserMapper users, CreditLogMapper credits) {
        this.users = users;
        this.credits = credits;
    }

    @Override
    public Result<ProfileView> profile() {
        Integer userId = UserContext.require().userId();
        var row = users.findById(userId);
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        return Result.ok(view(row));
    }

    @Override
    public Result<Page<CreditLogView>> credit(PageQuery query) {
        Integer userId = UserContext.require().userId();
        long total = credits.countByUser(userId);
        Page<CreditLogView> page = PageUtils.load(total, query, () -> credits
                .findByUser(userId, PageUtils.offset(query), PageUtils.pageSize(query)).stream()
                .map(row -> new CreditLogView(row.id, row.delta, row.balanceAfter, row.reason,
                        row.bizType, row.bizId, row.createdAt))
                .toList());
        return Result.ok(page);
    }

    private static ProfileView view(edu.csu.campusloop.entity.User row) {
        return new ProfileView(row.id, row.username, row.publicAlias, row.role, row.campus,
                row.creditScore, row.verifyStatus, row.avatarPath, row.phone);
    }
}
