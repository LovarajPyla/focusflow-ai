package ai.focusflow.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {
    public record Register(
            @NotBlank @Size(min = 3, max = 30)
            @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Use 3–30 letters, numbers, dots, underscores or hyphens.")
            String username,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank String confirmPassword) {}

    public record Login(@NotBlank @Size(min = 3, max = 254) String username, @NotBlank String password) {}
    public record ForgotPassword(@NotBlank @Email @Size(max = 254) String email) {}
    public record ResetPassword(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "Enter the six-digit code.") String otp,
            @NotBlank @Size(min = 8, max = 72) String newPassword,
            @NotBlank String confirmPassword) {}
    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds) {}

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofHours(24);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final JavaMailSender mail;
    private final String mailFrom;
    private final String googleClientId;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt,
            JavaMailSender mail, @Value("${app.mail-from:noreply@focusflow.local}") String mailFrom,
            @Value("${spring.security.oauth2.client.registration.google.client-id:}") String googleClientId) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.mail = mail;
        this.mailFrom = mailFrom;
        this.googleClientId = googleClientId;
    }

    @GetMapping("/config")
    public java.util.Map<String, Boolean> authConfig() {
        return java.util.Map.of("googleEnabled", googleClientId != null && !googleClientId.isBlank());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public String register(@Valid @RequestBody Register request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        validatePasswordBytes(request.password());
        if (!request.password().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists. Please choose another username.");
        }
        if (users.findByRecoveryEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already linked to an account.");
        }
        try {
            users.saveAndFlush(new AppUser(username, encoder.encode(request.password()), email));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username or email already exists. Please use different details.");
        }
        return "Account created successfully. Please sign in.";
    }

    @PostMapping("/login")
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse login(@Valid @RequestBody Login request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByUsernameForUpdate(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password."));
        Instant now = Instant.now();
        if (user.isLockedAt(now)) {
            long seconds = Duration.between(now, user.getLockedUntil()).toSeconds();
            long minutes = Math.max(1, (seconds + 59) / 60);
            throw new ResponseStatusException(HttpStatus.LOCKED,
                    "Too many failed attempts. Try again in approximately " + minutes + " minutes.");
        }
        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.recordFailedLogin(now);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                throw new ResponseStatusException(HttpStatus.LOCKED, "Five failed attempts. Your account is locked for 24 hours.");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid username or password. " + (MAX_FAILED_ATTEMPTS - attempts)
                            + " attempts remaining before a 24-hour lock.");
        }
        user.recordSuccessfulLogin();
        return new AuthResponse(jwt.issue(user), "Bearer", 900);
    }

    @PostMapping("/forgot-password")
    @Transactional
    public String forgotPassword(@Valid @RequestBody ForgotPassword request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        users.findByRecoveryEmailIgnoreCase(email).ifPresent(user -> {
            String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
            user.issueResetOtp(encoder.encode(otp), Instant.now().plus(Duration.ofMinutes(10)));
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(email);
            message.setSubject("FocusFlow AI password reset code");
            message.setText("Your password reset code is " + otp
                    + ". It expires in 10 minutes. If you did not request this, ignore this email.");
            try {
                mail.send(message);
            } catch (RuntimeException exception) {
                user.clearResetOtp();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "We could not send the reset email. Please try again later.");
            }
        });
        // Do not reveal whether an email address is registered.
        return "If an account exists for that email, a password reset code has been sent.";
    }

    @PostMapping("/reset-password")
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public String resetPassword(@Valid @RequestBody ResetPassword request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByRecoveryEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code."));
        Instant now = Instant.now();
        if (user.getResetOtpHash() == null || user.getResetOtpExpiresAt() == null
                || user.getResetOtpExpiresAt().isBefore(now)) {
            user.clearResetOtp();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code. Request a new code.");
        }
        if (user.getResetOtpAttempts() >= 5 || !encoder.matches(request.otp(), user.getResetOtpHash())) {
            user.recordResetOtpFailure();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code.");
        }
        validatePasswordBytes(request.newPassword());
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        user.setPasswordHash(encoder.encode(request.newPassword()));
        user.recordSuccessfulLogin();
        user.clearResetOtp();
        return "Password updated successfully. Please sign in with your new password.";
    }

    private void validatePasswordBytes(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 UTF-8 bytes.");
        }
    }
}
