package edu.csu.campusloop.common;

import edu.csu.campusloop.util.JsonUtil;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class CacheService {
    private static final Logger LOG = LoggerFactory.getLogger(CacheService.class);
    private static final DefaultRedisScript<Long> INCREMENT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            return count
            """, Long.class);
    private final StringRedisTemplate redis;
    private final JsonUtil json;

    public CacheService(StringRedisTemplate redis, JsonUtil json) {
        this.redis = redis;
        this.json = json;
    }

    public <T> T getJson(String key, Class<T> type) {
        return attempt("get", null, () -> {
            String value = redis.opsForValue().get(key);
            return value == null ? null : json.parse(value, type);
        });
    }

    public void setJson(String key, Object value, Duration ttl) {
        attempt("set", null, () -> {
            redis.opsForValue().set(key, json.toJson(value), ttl);
            return null;
        });
    }

    public void zAddScore(String key, Object member, double score) {
        attempt("increment score", null, () -> redis.opsForZSet().incrementScore(key, member.toString(), score));
    }

    public Set<String> zTopN(String key, int n) {
        if (n <= 0) {
            return Set.of();
        }
        return attempt("top scores", Set.of(), () -> {
            Set<String> values = redis.opsForZSet().reverseRange(key, 0, n - 1L);
            return values == null ? Set.of() : values;
        });
    }

    public void expire(String key, Duration ttl) {
        attempt("expire", null, () -> {
            redis.expire(key, ttl);
            return null;
        });
    }

    public long incrWithTtl(String key, Duration ttl) {
        Long value = attempt("increment", -1L,
                () -> redis.execute(INCREMENT, List.of(key), Long.toString(ttl.toMillis())));
        return value == null ? -1L : value;
    }

    public void del(String key) {
        attempt("delete", null, () -> redis.delete(key));
    }

    public boolean tryLock(String key, Duration ttl) {
        return Boolean.TRUE.equals(attempt("lock", false, () -> redis.opsForValue().setIfAbsent(key, "1", ttl)));
    }

    private <T> T attempt(String operation, T fallback, Supplier<T> action) {
        try {
            return action.get();
        } catch (RuntimeException unavailable) {
            LOG.warn("Redis {} degraded: {}", operation, unavailable.getClass().getSimpleName());
            return fallback;
        }
    }
}
