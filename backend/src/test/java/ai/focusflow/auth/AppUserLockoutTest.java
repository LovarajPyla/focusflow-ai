package ai.focusflow.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AppUserLockoutTest {

    @Test
    void locksAfterFiveFailuresAndResetsCounterAfterLockExpires() {
        AppUser user = new AppUser("alice", "hash", "alice@example.com", false);
        Instant start = Instant.parse("2026-12-30T10:00:00Z");

        for (int i = 1; i <= 4; i++) {
            assertThat(user.recordFailedLogin(start)).isEqualTo(i);
            assertThat(user.isLockedAt(start)).isFalse();
        }

        assertThat(user.recordFailedLogin(start)).isEqualTo(5);
        assertThat(user.isLockedAt(start.plusSeconds(60))).isTrue();

        // Once 24 hours elapse, the next single failure should start a fresh budget (attempt 1 of 5).
        Instant afterExpiry = start.plus(AppUser.LOCK_DURATION).plusSeconds(1);
        assertThat(user.isLockedAt(afterExpiry)).isFalse();
        assertThat(user.recordFailedLogin(afterExpiry)).isEqualTo(1);
        assertThat(user.isLockedAt(afterExpiry)).isFalse();
    }

    @Test
    void passwordChangeIncrementsTokenVersion() {
        AppUser user = new AppUser("alice", "hash1", "alice@example.com", false);
        assertThat(user.getTokenVersion()).isEqualTo(0);

        user.setPasswordHash("hash2");
        assertThat(user.getTokenVersion()).isEqualTo(1);
    }
}
