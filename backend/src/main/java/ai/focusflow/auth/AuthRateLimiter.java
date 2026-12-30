package ai.focusflow.auth;

import java.time.Duration;

public interface AuthRateLimiter {
    boolean allow(String key, int maxRequests, Duration window);
}
