package ai.focusflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class RedisAuthRateLimiterTest {

    @Test
    void allowsUpToLimitUsingAtomicLuaScript() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), eq("60000")))
                .thenReturn(1L, 2L, 3L);

        RedisAuthRateLimiter limiter = new RedisAuthRateLimiter(redis);

        assertThat(limiter.allow("login:127.0.0.1", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.allow("login:127.0.0.1", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.allow("login:127.0.0.1", 2, Duration.ofMinutes(1))).isFalse();
    }
}
