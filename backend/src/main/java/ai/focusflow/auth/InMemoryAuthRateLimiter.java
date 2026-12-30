package ai.focusflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "memory", matchIfMissing = true)
public class InMemoryAuthRateLimiter implements AuthRateLimiter {
    private static final int MAX_ENTRIES = 10_000;

    private record WindowBucket(Instant windowStart, int count) {}

    private final Map<String, WindowBucket> buckets = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryAuthRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean allow(String key, int maxRequests, Duration window) {
        Instant now = clock.instant();
        if (buckets.size() > MAX_ENTRIES) {
            buckets.entrySet().removeIf(entry -> entry.getValue().windowStart().plus(window).isBefore(now));
        }
        WindowBucket updated = buckets.compute(key, (k, existing) -> {
            if (existing == null || !existing.windowStart().plus(window).isAfter(now)) {
                return new WindowBucket(now, 1);
            }
            return new WindowBucket(existing.windowStart(), existing.count() + 1);
        });
        return updated.count() <= maxRequests;
    }
}
