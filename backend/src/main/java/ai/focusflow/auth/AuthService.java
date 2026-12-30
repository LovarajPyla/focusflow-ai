package ai.focusflow.auth;

import ai.focusflow.common.BusinessRuleException;
import ai.focusflow.common.ConflictException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(15);
    private static final int MAX_AUTH_REQUESTS_PER_WINDOW = 20;
    private static final int MAX_FORGOT_REQUESTS_PER_WINDOW = 3;

    public record AuthTokens(String accessToken, String tokenType, long expiresInSeconds) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy passwordPolicy;
    private final TokenIssuer tokenIssuer;
    private final AuthEmailSender emailSender;
    private final AuthRateLimiter rateLimiter;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;
    private final Clock clock;

    public AuthService(
            UserRepository users,
            PasswordEncoder encoder,
            PasswordPolicy passwordPolicy,
            TokenIssuer tokenIssuer,
            AuthEmailSender emailSender,
            AuthRateLimiter rateLimiter,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations,
            Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.passwordPolicy = passwordPolicy;
        this.tokenIssuer = tokenIssuer;
        this.emailSender = emailSender;
        this.rateLimiter = rateLimiter;
        this.clientRegistrations = clientRegistrations;
        this.clock = clock;
    }

    public boolean isGoogleEnabled() {
        return clientRegistrations.getIfAvailable() != null;
    }

    @Transactional
    public String register(String rawUsername, String rawEmail, String password, String confirmPassword, String clientKey) {
        enforceRateLimit("register:" + clientKey, MAX_AUTH_REQUESTS_PER_WINDOW);
        String username = normalize(rawUsername);
        String email = normalize(rawEmail);
        passwordPolicy.validate(password, confirmPassword);

        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Username already exists. Please choose another username.");
        }
        if (users.findByRecoveryEmailIgnoreCase(email).isPresent()) {
            throw new ConflictException("This email is already linked to an account.");
        }
        try {
            // Local registrations remain unverified until email ownership is proven (e.g. OTP),
            // preventing pre-account takeover via Google OAuth email matching.
            users.saveAndFlush(new AppUser(username, encoder.encode(password), email, false));
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("Username or email already exists. Please use different details.");
        }
        return "Account created successfully. Please sign in.";
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthTokens login(String rawUsername, String password, String clientKey) {
        enforceRateLimit("login:" + clientKey, MAX_AUTH_REQUESTS_PER_WINDOW);
        String username = normalize(rawUsername);
        AppUser user = users.findByUsernameForUpdate(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password."));

        Instant now = clock.instant();
        if (user.isLockedAt(now)) {
            long seconds = Duration.between(now, user.getLockedUntil()).toSeconds();
            long minutes = Math.max(1, (seconds + 59) / 60);
            throw new ResponseStatusException(
                    HttpStatus.LOCKED,
                    "Too many failed attempts. Try again in approximately " + minutes + " minutes.");
        }
        if (!encoder.matches(password, user.getPasswordHash())) {
            int attempts = user.recordFailedLogin(now);
            if (attempts >= AppUser.MAX_FAILED_LOGIN_ATTEMPTS) {
                throw new ResponseStatusException(
                        HttpStatus.LOCKED,
                        "Five failed attempts. Your account is locked for 24 hours.");
            }
            int remaining = AppUser.MAX_FAILED_LOGIN_ATTEMPTS - attempts;
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid username or password. " + remaining + " attempts remaining before a 24-hour lock.");
        }

        user.recordSuccessfulLogin();
        return new AuthTokens(tokenIssuer.issue(user), "Bearer", tokenIssuer.expiresInSeconds());
    }

    @Transactional
    public String forgotPassword(String rawEmail, String clientKey) {
        String email = normalize(rawEmail);
        enforceRateLimit("forgot:" + clientKey + ":" + email, MAX_FORGOT_REQUESTS_PER_WINDOW);

        users.findByRecoveryEmailIgnoreCase(email).ifPresent(user -> {
            String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
            user.issueResetOtp(encoder.encode(otp), clock.instant().plus(AppUser.RESET_OTP_TTL));
            try {
                emailSender.sendPasswordResetOtp(email, otp);
            } catch (RuntimeException exception) {
                // Keep HTTP response identical whether or not the email exists to prevent enumeration.
                log.warn("Failed to deliver password reset OTP email", exception);
                user.clearResetOtp();
            }
        });
        return "If an account exists for that email, a password reset code has been sent.";
    }

    @Transactional(noRollbackFor = BusinessRuleException.class)
    public String resetPassword(String rawEmail, String otp, String newPassword, String confirmPassword, String clientKey) {
        String email = normalize(rawEmail);
        enforceRateLimit("reset:" + clientKey, MAX_AUTH_REQUESTS_PER_WINDOW);

        AppUser user = users.findByRecoveryEmailForUpdate(email)
                .orElseThrow(() -> new BusinessRuleException("Invalid or expired reset code."));

        Instant now = clock.instant();
        if (user.getResetOtpHash() == null || user.getResetOtpExpiresAt() == null
                || user.getResetOtpExpiresAt().isBefore(now)) {
            user.clearResetOtp();
            throw new BusinessRuleException("Invalid or expired reset code. Request a new code.");
        }
        if (user.getResetOtpAttempts() >= AppUser.MAX_RESET_OTP_ATTEMPTS
                || !encoder.matches(otp, user.getResetOtpHash())) {
            user.recordResetOtpFailure();
            throw new BusinessRuleException("Invalid or expired reset code.");
        }

        passwordPolicy.validate(newPassword, confirmPassword);
        user.setPasswordHash(encoder.encode(newPassword));
        user.markEmailVerified();
        user.recordSuccessfulLogin();
        user.clearResetOtp();
        return "Password updated successfully. Please sign in with your new password.";
    }

    private void enforceRateLimit(String key, int limit) {
        if (!rateLimiter.allow(key, limit, RATE_LIMIT_WINDOW)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many requests. Please wait before trying again.");
        }
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
