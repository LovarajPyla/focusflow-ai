package ai.focusflow.auth;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * Multi-replica distributed rate limiter backed by Redis using an atomic Lua INCR + PEXPIRE script.
 * Enabled with app.rate-limit.store=redis.
 */
@Component
@ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "redis")
public class RedisAuthRateLimiter implements AuthRateLimiter {
    private static final String KEY_PREFIX = "focusflow:rl:";
    private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL = new DefaultRedisScript<>(
            """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """,
            Long.class);

    private final StringRedisTemplate redis;

    public RedisAuthRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean allow(String key, int maxRequests, Duration window) {
        Long count = redis.execute(
                INCREMENT_WITH_TTL,
                List.of(KEY_PREFIX + key),
                String.valueOf(Math.max(1L, window.toMillis())));
        return count != null && count <= maxRequests;
    }
}
