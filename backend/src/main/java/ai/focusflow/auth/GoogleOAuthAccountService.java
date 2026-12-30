package ai.focusflow.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoogleOAuthAccountService {
    public static final class GoogleAuthException extends RuntimeException {
        private final String errorCode;

        public GoogleAuthException(String errorCode, String message) {
            super(message);
            this.errorCode = errorCode;
        }

        public String getErrorCode() {
            return errorCode;
        }
    }

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final TokenIssuer tokenIssuer;

    public GoogleOAuthAccountService(UserRepository users, PasswordEncoder encoder, TokenIssuer tokenIssuer) {
        this.users = users;
        this.encoder = encoder;
        this.tokenIssuer = tokenIssuer;
    }

    @Transactional
    public String authenticateOrCreate(String subject, String rawEmail, Boolean emailVerified) {
        if (subject == null || subject.isBlank() || rawEmail == null || !Boolean.TRUE.equals(emailVerified)) {
            throw new GoogleAuthException("google_email_not_verified", "Google did not provide a verified email address.");
        }
        String verifiedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByGoogleSubject(subject).orElseGet(() -> linkOrCreate(subject, verifiedEmail));
        user.recordSuccessfulLogin();
        return tokenIssuer.issue(user);
    }

    private AppUser linkOrCreate(String subject, String verifiedEmail) {
        AppUser existing = users.findByRecoveryEmailIgnoreCase(verifiedEmail).orElse(null);
        if (existing != null) {
            if (!existing.isEmailVerified()) {
                // Refuse auto-linking onto an unverified local account to prevent pre-account takeover.
                throw new GoogleAuthException(
                        "account_email_unverified",
                        "An unverified account already uses this email. Please verify or reset your password first.");
            }
            if (existing.getGoogleSubject() != null && !existing.getGoogleSubject().equals(subject)) {
                throw new GoogleAuthException(
                        "google_identity_conflict",
                        "This account is already linked to a different Google identity.");
            }
            existing.linkGoogle(subject, verifiedEmail);
            return users.save(existing);
        }

        String username = generateUniqueUsername(subject);
        AppUser created = new AppUser(username, encoder.encode(UUID.randomUUID().toString()), verifiedEmail, true);
        created.linkGoogle(subject, verifiedEmail);
        try {
            return users.saveAndFlush(created);
        } catch (DataIntegrityViolationException exception) {
            return users.findByGoogleSubject(subject)
                    .orElseThrow(() -> new GoogleAuthException(
                            "google_sign_in_failed",
                            "Unable to create Google account."));
        }
    }

    private String generateUniqueUsername(String subject) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(subject.getBytes(StandardCharsets.UTF_8));
            return "google_" + HexFormat.of().formatHex(digest, 0, 10);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }
}
