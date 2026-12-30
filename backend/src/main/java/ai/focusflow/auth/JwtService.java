package ai.focusflow.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService implements TokenIssuer {
    private static final String VERSION_CLAIM = "ver";

    private final SecretKey key;
    private final long expirationSeconds;
    private final Clock clock;

    public JwtService(
            @Value("${app.jwt-secret:}") String secret,
            @Value("${app.jwt-expiration-seconds:900}") long expirationSeconds,
            Clock clock) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("APP_JWT_SECRET must be set to at least 32 UTF-8 bytes.");
        }
        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException("app.jwt-expiration-seconds must be positive.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = expirationSeconds;
        this.clock = clock;
    }

    @Override
    public String issue(AppUser user) {
        Instant now = clock.instant();
        var builder = Jwts.builder()
                .subject(user.getId())
                .claim(VERSION_CLAIM, user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)));
        if (user.getRecoveryEmail() != null) {
            builder.claim("email", user.getRecoveryEmail());
        }
        return builder.signWith(key).compact();
    }

    @Override
    public TokenClaims parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Integer version = claims.get(VERSION_CLAIM, Integer.class);
        return new TokenClaims(claims.getSubject(), version == null ? 0 : version);
    }

    public String subject(String token) {
        return parse(token).userId();
    }

    @Override
    public long expiresInSeconds() {
        return expirationSeconds;
    }
}
