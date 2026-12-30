package ai.focusflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RefreshTokenService {
    public record IssuedRefreshToken(String rawToken, Instant expiresAt) {}
    public record RotatedSession(AppUser user, IssuedRefreshToken refreshToken) {}

    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final Clock clock;
    private final Duration refreshTtl;

    public RefreshTokenService(
            RefreshTokenRepository tokens,
            UserRepository users,
            Clock clock,
            @Value("${app.refresh-token-expiration-days:7}") long expirationDays) {
        this.tokens = tokens;
        this.users = users;
        this.clock = clock;
        this.refreshTtl = Duration.ofDays(Math.max(1, expirationDays));
    }

    @Transactional
    public IssuedRefreshToken issue(String userId) {
        return createToken(userId, UUID.randomUUID().toString(), clock.instant());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public RotatedSession rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is missing.");
        }
        String hash = TokenHash.sha256Hex(rawToken);
        RefreshToken existing = tokens.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token."));

        Instant now = clock.instant();
        if (existing.isRevoked()) {
            // Token reuse detected: revoke the whole rotation family to neutralize stolen sessions.
            tokens.revokeFamily(existing.getFamilyId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token was already used. Please sign in again.");
        }
        if (existing.isExpiredAt(now)) {
            existing.revoke(now, null);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again.");
        }

        AppUser user = users.findById(existing.getUserId())
                .orElseThrow(() -> {
                    existing.revoke(now, null);
                    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account no longer exists.");
                });

        IssuedRefreshToken replacement = createToken(user.getId(), existing.getFamilyId(), now);
        existing.revoke(now, TokenHash.sha256Hex(replacement.rawToken()));
        return new RotatedSession(user, replacement);
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        tokens.findByTokenHashForUpdate(TokenHash.sha256Hex(rawToken))
                .ifPresent(token -> {
                    if (!token.isRevoked()) {
                        token.revoke(now, null);
                    }
                });
    }

    @Transactional
    public void revokeAllForUser(String userId) {
        tokens.revokeAllForUser(userId, clock.instant());
    }

    public Duration ttl() {
        return refreshTtl;
    }

    private IssuedRefreshToken createToken(String userId, String familyId, Instant now) {
        String raw = TokenHash.randomOpaqueToken();
        Instant expiresAt = now.plus(refreshTtl);
        tokens.save(new RefreshToken(TokenHash.sha256Hex(raw), userId, familyId, now, expiresAt));
        return new IssuedRefreshToken(raw, expiresAt);
    }
}
