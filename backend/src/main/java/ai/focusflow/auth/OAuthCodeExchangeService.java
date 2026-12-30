package ai.focusflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OAuthCodeExchangeService {
    public static final Duration CODE_TTL = Duration.ofSeconds(60);

    private final OAuthLoginCodeRepository codes;
    private final UserRepository users;
    private final Clock clock;

    public OAuthCodeExchangeService(OAuthLoginCodeRepository codes, UserRepository users, Clock clock) {
        this.codes = codes;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public String createCode(String userId) {
        String rawCode = TokenHash.randomOpaqueToken();
        codes.save(new OAuthLoginCode(TokenHash.sha256Hex(rawCode), userId, clock.instant().plus(CODE_TTL)));
        return rawCode;
    }

    @Transactional
    public AppUser consume(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OAuth exchange code is required.");
        }
        OAuthLoginCode code = codes.findByCodeHashForUpdate(TokenHash.sha256Hex(rawCode))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired sign-in code."));

        Instant now = clock.instant();
        if (code.isUsed() || code.isExpiredAt(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired sign-in code.");
        }
        code.markUsed(now);

        return users.findById(code.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found."));
    }
}
