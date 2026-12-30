package ai.focusflow.auth;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserPreferenceService implements UserPreferencePort {
    private final UserRepository users;

    public UserPreferenceService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId timezoneForUser(String userId) {
        return users.findTimezoneById(userId)
                .map(this::safeParseZone)
                .orElse(ZoneOffset.UTC);
    }

    private ZoneId safeParseZone(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            return ZoneId.of(zoneId);
        } catch (DateTimeException ignored) {
            return ZoneOffset.UTC;
        }
    }
}
