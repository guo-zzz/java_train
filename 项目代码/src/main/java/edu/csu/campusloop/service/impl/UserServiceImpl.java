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
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.service.UserService;
import edu.csu.campusloop.vo.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserServiceImpl implements UserService {
    private final UserMapper users;
    private final SysDictMapper dictionary;
    private final BCryptPasswordEncoder passwords;
    private final SessionManager sessions;
    private final ProfileService profiles;
    private final FileStorageService storage;

    public UserServiceImpl(UserMapper users, SysDictMapper dictionary, BCryptPasswordEncoder passwords,
                           SessionManager sessions, ProfileService profiles, FileStorageService storage) {
        this.users = users;
        this.dictionary = dictionary;
        this.passwords = passwords;
        this.sessions = sessions;
        this.profiles = profiles;
        this.storage = storage;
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

    @Override
    @AuditLog(operation = "user.avatar.update", bizType = "user")
    @Transactional(rollbackFor = Exception.class)
    public Result<ProfileView> uploadAvatar(MultipartFile file) {
        Integer userId = UserContext.require().userId();
        var current = users.findById(userId);
        BizException.isTrue(current != null, ResultCode.NOT_LOGIN);
        // 文件先落盘并登记事务回滚清理；后续写库失败时由存储服务在回滚完成后删除新文件。
        var stored = storage.store(file, FileStorageService.FileKind.AVATAR);
        BizException.isTrue(users.updateAvatar(userId, stored.relativePath()) == 1, ResultCode.SYSTEM_ERROR);
        String previous = current.avatarPath;
        if (previous != null && previous.startsWith("upload/avatar/") && !previous.equals(stored.relativePath())
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            // 旧头像只在事务提交成功后删除，避免回滚后资料仍指向已被删除的旧文件。
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storage.deleteQuietly(previous);
                }
            });
        }
        // 审计摘要只记录首次上传还是更换，不写入文件路径；失败时 AuditAspect 不会落关键审计。
        AuditContext.change(userId, null, null, null, previous == null || previous.isBlank() ? "首次上传头像" : "更换头像");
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
