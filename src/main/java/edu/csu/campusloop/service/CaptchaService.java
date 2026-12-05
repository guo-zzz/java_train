package edu.csu.campusloop.service;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.util.IdGen;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CaptchaService {
    private static final DefaultRedisScript<Long> ISSUE = new DefaultRedisScript<>("""
            local time = redis.call('TIME')
            local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)
            local window = tonumber(ARGV[2])
            redis.call('ZREMRANGEBYSCORE', KEYS[2], '-inf', now - window)
            redis.call('ZREMRANGEBYSCORE', KEYS[3], '-inf', now - window)
            if redis.call('ZCOUNT', KEYS[2], '(' .. (now - 60000), '+inf') > 0
                or redis.call('ZCARD', KEYS[2]) >= 5 or redis.call('ZCARD', KEYS[3]) >= 20 then
                return 0
            end
            for i = 2, 3 do
                redis.call('ZADD', KEYS[i], now, ARGV[4])
                redis.call('PEXPIRE', KEYS[i], window)
            end
            redis.call('SET', KEYS[1], ARGV[1] .. ':5', 'PX', ARGV[3])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>("""
            local entry = redis.call('GET', KEYS[1])
            if not entry then return 0 end
            local digest, remaining = string.match(entry, '^([^:]+):([1-5])$')
            if digest ~= ARGV[1] then return 0 end
            if ARGV[2] == '1' or tonumber(remaining) == 1 then
                redis.call('DEL', KEYS[1])
            else
                redis.call('SET', KEYS[1], digest .. ':' .. (tonumber(remaining) - 1), 'KEEPTTL')
            end
            return tonumber(ARGV[2])
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectProvider<JavaMailSender> mail;
    private final BCryptPasswordEncoder passwords;
    private final SecureRandom random = new SecureRandom();
    private final Set<String> domains;
    private final String sender;

    public CaptchaService(StringRedisTemplate redis, ObjectProvider<JavaMailSender> mail, BCryptPasswordEncoder passwords,
                          @Value("${campus-loop.auth.email-domains}") String domains,
                          @Value("${campus-loop.auth.mail-from}") String sender) {
        this.redis = redis;
        this.mail = mail;
        this.passwords = passwords;
        this.domains = Arrays.stream(domains.split(","))
                .map(domain -> domain.strip().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        this.sender = sender;
    }

    public String campusEmail(String email) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        int separator = normalized.lastIndexOf('@');
        BizException.isTrue(separator > 0 && domains.contains(normalized.substring(separator + 1)), ResultCode.PARAM_ERROR);
        return normalized;
    }

    public void send(String email, String remoteAddress) {
        String recipient = campusEmail(email);
        var mailSender = mail.getIfAvailable();
        BizException.isTrue(mailSender != null && !sender.isBlank(), ResultCode.DEPENDENCY_DOWN);
        String emailHash = HashUtil.emailHash(recipient);
        String codeKey = RedisKeys.verifyCode(emailHash);
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String digest = passwords.encode(code);
        Long issued;
        try {
            issued = redis.execute(ISSUE, List.of(codeKey, RedisKeys.mailRate(emailHash),
                            RedisKeys.mailSourceRate(HashUtil.sha256(remoteAddress))), digest,
                    Long.toString(RedisKeys.MAIL_RATE_TTL.toMillis()),
                    Long.toString(RedisKeys.VERIFICATION_TTL.toMillis()), IdGen.token());
        } catch (DataAccessException unavailable) {
            throw new BizException(ResultCode.DEPENDENCY_DOWN);
        }
        BizException.isTrue(issued != null, ResultCode.DEPENDENCY_DOWN);
        BizException.isTrue(issued == 1L, ResultCode.TOO_FREQUENT);

        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(recipient);
        message.setSubject("校园闲置互助流转平台验证码");
        message.setText("你的注册验证码是 " + code + "，5 分钟内有效。");
        try {
            mailSender.send(message);
        } catch (MailException unavailable) {
            try {
                redis.execute(CONSUME, List.of(codeKey), digest, "1");
            } catch (DataAccessException ignored) {
                // Keep the original mail failure. The undisclosed code expires in Redis.
            }
            throw new BizException(ResultCode.DEPENDENCY_DOWN);
        }
    }

    public void consume(String email, String code) {
        String key = RedisKeys.verifyCode(HashUtil.emailHash(email));
        try {
            String entry = redis.opsForValue().get(key);
            int separator = entry == null ? -1 : entry.indexOf(':');
            BizException.isTrue(separator > 0, ResultCode.CAPTCHA_INVALID);
            String digest = entry.substring(0, separator);
            boolean matches = passwords.matches(code, digest);
            Long consumed = redis.execute(CONSUME, List.of(key), digest, matches ? "1" : "0");
            BizException.isTrue(Long.valueOf(1L).equals(consumed), ResultCode.CAPTCHA_INVALID);
        } catch (DataAccessException unavailable) {
            throw new BizException(ResultCode.CAPTCHA_INVALID, "验证码暂无法校验，请稍后重试");
        }
    }
}
