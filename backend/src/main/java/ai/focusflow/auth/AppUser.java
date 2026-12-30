package ai.focusflow.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
    public static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    public static final int MAX_RESET_OTP_ATTEMPTS = 5;
    public static final int MAX_VERIFY_OTP_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofHours(24);
    public static final Duration RESET_OTP_TTL = Duration.ofMinutes(10);
    public static final Duration VERIFY_OTP_TTL = Duration.ofMinutes(10);
    public static final String DEFAULT_TIMEZONE = "UTC";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    // Legacy column name is retained to preserve existing accounts and foreign keys.
    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(name = "recovery_email", unique = true, length = 254)
    private String recoveryEmail;

    @Column(name = "google_subject", unique = true, length = 255)
    private String googleSubject;

    @Column(nullable = false)
    private boolean emailVerified = false;

    @Column(name = "timezone", nullable = false, length = 64, columnDefinition = "varchar(64) default 'UTC'")
    private String timezone = DEFAULT_TIMEZONE;

    @Column(nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "token_version", nullable = false, columnDefinition = "integer default 0")
    private int tokenVersion = 0;

    private Instant lockedUntil;
    private String resetOtpHash;
    private Instant resetOtpExpiresAt;
    private int resetOtpAttempts;

    @Column(name = "verify_otp_hash")
    private String verifyOtpHash;

    @Column(name = "verify_otp_expires_at")
    private Instant verifyOtpExpiresAt;

    @Column(name = "verify_otp_attempts", nullable = false, columnDefinition = "integer default 0")
    private int verifyOtpAttempts;

    protected AppUser() {}

    public AppUser(String username, String passwordHash, String recoveryEmail) {
        this(username, passwordHash, recoveryEmail, false);
    }

    public AppUser(String username, String passwordHash, String recoveryEmail, boolean emailVerified) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.recoveryEmail = recoveryEmail;
        this.emailVerified = emailVerified;
        this.timezone = DEFAULT_TIMEZONE;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getRecoveryEmail() { return recoveryEmail; }
    public String getGoogleSubject() { return googleSubject; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getTimezone() { return timezone == null || timezone.isBlank() ? DEFAULT_TIMEZONE : timezone; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public int getTokenVersion() { return tokenVersion; }
    public Instant getLockedUntil() { return lockedUntil; }
    public String getResetOtpHash() { return resetOtpHash; }
    public Instant getResetOtpExpiresAt() { return resetOtpExpiresAt; }
    public int getResetOtpAttempts() { return resetOtpAttempts; }
    public String getVerifyOtpHash() { return verifyOtpHash; }
    public Instant getVerifyOtpExpiresAt() { return verifyOtpExpiresAt; }
    public int getVerifyOtpAttempts() { return verifyOtpAttempts; }

    /**
     * Alias retained for backwards compatibility. Note that the legacy DB column named
     * "email" stores {@link #username}, not {@link #recoveryEmail}.
     */
    public String getEmail() { return recoveryEmail; }

    public void linkGoogle(String subject, String verifiedEmail) {
        this.googleSubject = subject;
        this.recoveryEmail = verifiedEmail;
        this.emailVerified = true;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
        clearVerificationOtp();
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        this.tokenVersion++;
    }

    public void revokeTokens() {
        this.tokenVersion++;
    }

    public void issueResetOtp(String otpHash, Instant expiresAt) {
        this.resetOtpHash = otpHash;
        this.resetOtpExpiresAt = expiresAt;
        this.resetOtpAttempts = 0;
    }

    public void recordResetOtpFailure() {
        resetOtpAttempts++;
        if (resetOtpAttempts >= MAX_RESET_OTP_ATTEMPTS) {
            clearResetOtp();
        }
    }

    public void clearResetOtp() {
        resetOtpHash = null;
        resetOtpExpiresAt = null;
        resetOtpAttempts = 0;
    }

    public void issueVerificationOtp(String otpHash, Instant expiresAt) {
        this.verifyOtpHash = otpHash;
        this.verifyOtpExpiresAt = expiresAt;
        this.verifyOtpAttempts = 0;
    }

    public void recordVerificationOtpFailure() {
        verifyOtpAttempts++;
        if (verifyOtpAttempts >= MAX_VERIFY_OTP_ATTEMPTS) {
            clearVerificationOtp();
        }
    }

    public void clearVerificationOtp() {
        verifyOtpHash = null;
        verifyOtpExpiresAt = null;
        verifyOtpAttempts = 0;
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public int recordFailedLogin(Instant now) {
        if (lockedUntil != null && !lockedUntil.isAfter(now)) {
            failedLoginAttempts = 0;
            lockedUntil = null;
        }
        failedLoginAttempts++;
        if (failedLoginAttempts >= MAX_FAILED_LOGIN_ATTEMPTS) {
            lockedUntil = now.plus(LOCK_DURATION);
        }
        return failedLoginAttempts;
    }

    public void recordSuccessfulLogin() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }
}
