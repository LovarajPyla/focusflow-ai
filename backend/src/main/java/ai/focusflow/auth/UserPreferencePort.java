package ai.focusflow.auth;

import java.time.ZoneId;

/**
 * Narrow read-only port so notifications and planning respect each user's timezone
 * without coupling to UserRepository or AppUser.
 */
public interface UserPreferencePort {
    ZoneId timezoneForUser(String userId);
}
