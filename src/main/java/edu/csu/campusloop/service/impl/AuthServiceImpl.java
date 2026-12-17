package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.AuditContext;
import edu.csu.campusloop.common.AuditLog;
import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Idempotent;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.SessionManager;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.LoginDto;
import edu.csu.campusloop.dto.RegisterDto;
import edu.csu.campusloop.dto.SendCodeDto;
import edu.csu.campusloop.dto.SubmitVerifyDto;
import edu.csu.campusloop.entity.User;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.AuthService;
import edu.csu.campusloop.service.CaptchaService;
import edu.csu.campusloop.util.AliasGen;
import edu.csu.campusloop.util.IdGen;
import edu.csu.campusloop.util.TimeUtil;
import edu.csu.campusloop.vo.LoginView;
import edu.csu.campusloop.vo.RegisterView;
import edu.csu.campusloop.vo.VerifyStatusView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.dto.CreditEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuthServiceImpl implements AuthService {
    private final UserMapper users;
    private final CreditService credit;
    private final BCryptPasswordEncoder passwords;
    private final SessionManager sessions;
    private final CaptchaService captcha;
    private final SysDictMapper dictionary;
    private final TransactionTemplate transaction;
    private final String absentUserDigest;

    public AuthServiceImpl(CreditService credit, UserMapper users, BCryptPasswordEncoder passwords, SessionManager sessions,
                           CaptchaService captcha, SysDictMapper dictionary, PlatformTransactionManager transactions) {
        this.users = users;
        this.credit = credit;
        this.passwords = passwords;
        this.sessions = sessions;
        this.captcha = captcha;
        this.dictionary = dictionary;
        this.transaction = new TransactionTemplate(transactions);
        this.absentUserDigest = passwords.encode(IdGen.token());
    }

    @Override
    public Result<LoginView> login(LoginDto input, HttpServletRequest request) {
        String username = input.username().strip();
        BizException.isTrue(username.length() >= 3, ResultCode.PARAM_ERROR);
        var attempt = transaction.execute(status -> authenticate(username, input.password()));
        if (attempt.failure() != null) {
            return Result.fail(attempt.failure());
        }
        User user = attempt.user();
        sessions.login(request, user);
        String redirect = switch (Role.fromCode(user.role)) {
            case STUDENT -> "/home";
            case CLUB -> "/pages/ledger";
            case ADMIN -> "/pages/dashboard";
        };
        return Result.ok(new LoginView(user.id, user.username, user.role, user.campus, user.creditScore, redirect));
    }

    @Override
    public Result<Boolean> logout(HttpServletRequest request, HttpServletResponse response) {
        sessions.logout(request, response);
        return Result.ok(true);
    }

    @Override
    public Result<Boolean> sendCode(SendCodeDto input, String remoteAddress) {
        captcha.send(input.email(), remoteAddress);
        return Result.ok(true);
    }

    @Override
    public Result<RegisterView> register(RegisterDto input) {
        String username = input.username().strip();
        BizException.isTrue(username.length() >= 3, ResultCode.PARAM_ERROR);
        var campus = dictionary.findEnabled("campus", input.campus().strip());
        BizException.isTrue(campus != null, ResultCode.PARAM_ERROR);
        String email = captcha.campusEmail(input.email());
        captcha.consume(email, input.code());

        var user = new User();
        user.username = username;
        user.publicAlias = AliasGen.publicAlias();
        user.passwordHash = passwords.encode(input.password());
        user.email = email;
        user.studentNo = input.studentNo().strip();
        user.campus = campus.dictCode;
        user.role = Role.STUDENT.code();
        user.creditScore = 0; // 同一事务由初始积分流水记入 100 分
        user.verifyStatus = Statuses.Verify.EMAIL_VERIFIED.code();
        return transaction.execute(status -> {
            BizException.isTrue(users.insert(user) == 1, ResultCode.SYSTEM_ERROR);
            credit.apply(new CreditEvent("user:init:" + user.id, user.id, "init", 100,
                    "init", user.id, "注册初始积分"));
            return Result.ok(new RegisterView(user.id, user.verifyStatus));
        });
    }

    @Override
    @Idempotent(api = "API-064")
    @AuditLog(operation = "auth.verify.submit", bizType = "user")
    @Transactional(rollbackFor = Exception.class)
    public Result<VerifyStatusView> submitVerify(SubmitVerifyDto input) {
        var actor = UserContext.require();
        BizException.isTrue(actor.role() == Role.STUDENT, ResultCode.FORBIDDEN);
        var account = users.findSessionUser(actor.userId());
        BizException.isTrue(account != null, ResultCode.NOT_LOGIN);
        BizException.isTrue(account.status == Statuses.User.ENABLED.code(), ResultCode.ACCOUNT_DISABLED);
        int previous = account.verifyStatus;
        BizException.isTrue(previous == Statuses.Verify.UNVERIFIED.code()
                || previous == Statuses.Verify.EMAIL_VERIFIED.code()
                || previous == Statuses.Verify.REJECTED.code(), ResultCode.INVALID_STATE);
        int pending = Statuses.Verify.PENDING_REVIEW.code();
        BizException.isTrue(users.submitVerification(actor.userId(), input.realName().strip(),
                input.studentNo().strip(), previous, pending) == 1, ResultCode.INVALID_STATE);
        AuditContext.change(actor.userId(), previous, pending, null);
        return Result.ok(new VerifyStatusView(pending));
    }

    private Attempt authenticate(String username, String password) {
        var user = users.findByUsernameForUpdate(username);
        if (user == null) {
            passwords.matches(password, absentUserDigest);
            return new Attempt(null, ResultCode.LOGIN_FAIL);
        }
        if (user.status == Statuses.User.DISABLED.code()) {
            return new Attempt(null, ResultCode.ACCOUNT_DISABLED);
        }
        var now = TimeUtil.now();
        if (user.lockedUntil != null && user.lockedUntil.isAfter(now)) {
            return new Attempt(null, ResultCode.TOO_FREQUENT);
        }
        if (!passwords.matches(password, user.passwordHash)) {
            int count = user.lockedUntil == null ? user.failedCount + 1 : 1;
            boolean locked = count >= 5;
            BizException.isTrue(users.recordLogin(user.id, count, locked ? now.plusMinutes(10) : null) == 1,
                    ResultCode.SYSTEM_ERROR);
            return new Attempt(null, ResultCode.LOGIN_FAIL);
        }
        BizException.isTrue(users.recordLogin(user.id, 0, null) == 1, ResultCode.SYSTEM_ERROR);
        return new Attempt(user, null);
    }

    private record Attempt(User user, ResultCode failure) {
    }
}
