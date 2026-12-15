package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.SessionManager;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.ChangePwdDto;
import edu.csu.campusloop.dto.ProfileUpdateDto;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.service.UserService;
import edu.csu.campusloop.vo.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {
    private final UserMapper users;
    private final SysDictMapper dictionary;
    private final BCryptPasswordEncoder passwords;
    private final SessionManager sessions;
    private final ProfileService profiles;

    public UserServiceImpl(UserMapper users, SysDictMapper dictionary, BCryptPasswordEncoder passwords,
                           SessionManager sessions, ProfileService profiles) {
        this.users = users;
        this.dictionary = dictionary;
        this.passwords = passwords;
        this.sessions = sessions;
        this.profiles = profiles;
    }

    @Override
    @AuditLog(operation = "user.password", bizType = "user")
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> changePassword(ChangePwdDto input, HttpServletRequest request) {
        Integer userId = UserContext.require().userId();
        var row = users.findById(userId);
        BizException.isTrue(row != null, ResultCode.NOT_LOGIN);
        BizException.isTrue(passwords.matches(input.oldPassword(), row.passwordHash), ResultCode.WRONG_PASSWORD);
        BizException.isTrue(!input.oldPassword().equals(input.newPassword()), ResultCode.PARAM_ERROR);
        BizException.isTrue(users.updatePassword(userId, passwords.encode(input.newPassword())) == 1,
                ResultCode.SYSTEM_ERROR);
        AuditContext.change(userId, null, null, null);
        sessions.rotate(request);
        return Result.ok(true);
    }

    @Override
    @AuditLog(operation = "user.profile.update", bizType = "user")
    @Transactional(rollbackFor = Exception.class)
    public Result<ProfileView> updateProfile(ProfileUpdateDto input) {
        Integer userId = UserContext.require().userId();
        // 字段为 null 表示本次未提交该字段，保持原值；字段非 null 而 trim 后为空，表示主动清空。
        boolean touchPhone = input.phone() != null;
        boolean touchAvatar = input.avatarPath() != null;
        boolean touchCampus = input.campus() != null;
        BizException.isTrue(touchPhone || touchAvatar || touchCampus, ResultCode.PARAM_ERROR);
        String campus = touchCampus ? trimToNull(input.campus()) : null;
        if (touchCampus && campus != null) {
            BizException.isTrue(dictionary.findEnabled("campus", campus) != null, ResultCode.PARAM_ERROR);
        }
        var current = users.findById(userId);
        BizException.isTrue(current != null, ResultCode.NOT_LOGIN);
        String nextPhone = touchPhone ? trimToNull(input.phone()) : current.phone;
        String nextAvatar = touchAvatar ? trimToNull(input.avatarPath()) : current.avatarPath;
        String nextCampus = touchCampus ? campus : current.campus;
        BizException.isTrue(users.updateProfile(userId, nextPhone, nextAvatar, nextCampus) == 1,
                ResultCode.SYSTEM_ERROR);
        AuditContext.change(userId, null, null, null);
        return profiles.profile();
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.strip();
        return text.isEmpty() ? null : text;
    }
}
