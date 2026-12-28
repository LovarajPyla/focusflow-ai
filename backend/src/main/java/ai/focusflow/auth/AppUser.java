package ai.focusflow.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    // The legacy column name is retained to preserve existing accounts and foreign keys.
    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(name = "recovery_email", unique = true, length = 254)
    private String recoveryEmail;

    @Column(name = "google_subject", unique = true, length = 255)
    private String googleSubject;

    @Column(nullable = false)
    private boolean emailVerified = true;

    @Column(nullable = false)
    private int failedLoginAttempts = 0;

    private Instant lockedUntil;
    private String resetOtpHash;
    private Instant resetOtpExpiresAt;
    private int resetOtpAttempts;

    protected AppUser() {}

    public AppUser(String username, String passwordHash, String recoveryEmail) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.recoveryEmail = recoveryEmail;
        this.emailVerified = true;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return recoveryEmail; }
    public String getRecoveryEmail() { return recoveryEmail; }
    public String getGoogleSubject() { return googleSubject; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isEmailVerified() { return emailVerified; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public String getResetOtpHash() { return resetOtpHash; }
    public Instant getResetOtpExpiresAt() { return resetOtpExpiresAt; }
    public int getResetOtpAttempts() { return resetOtpAttempts; }

    public void linkGoogle(String subject, String verifiedEmail) {
        this.googleSubject = subject;
        this.recoveryEmail = verifiedEmail;
        this.emailVerified = true;
    }

    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public void issueResetOtp(String otpHash, Instant expiresAt) {
        this.resetOtpHash = otpHash;
        this.resetOtpExpiresAt = expiresAt;
        this.resetOtpAttempts = 0;
    }

    public void recordResetOtpFailure() {
        resetOtpAttempts++;
        if (resetOtpAttempts >= 5) clearResetOtp();
    }

    public void clearResetOtp() {
        resetOtpHash = null;
        resetOtpExpiresAt = null;
        resetOtpAttempts = 0;
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public int recordFailedLogin(Instant now) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= 5) lockedUntil = now.plusSeconds(24 * 60 * 60);
        return failedLoginAttempts;
    }

    public void recordSuccessfulLogin() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }
}
