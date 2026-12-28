package ai.focusflow.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;

@RestController
@RequestMapping("/auth")
public class AuthController {
    public record Register(@Email @NotBlank String email, @NotBlank @Size(min = 12, max = 100) String password) {}
    public record Login(@Email @NotBlank String email, @NotBlank String password) {}
    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds) {}

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofHours(24);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final JavaMailSender mail;
    private final String from;
    private final boolean mailEnabled;

    public AuthController(
            UserRepository users,
            PasswordEncoder encoder,
            JwtService jwt,
            JavaMailSender mail,
            @Value("${app.mail-from:noreply@focusflow.local}") String from,
            @Value("${app.mail-enabled:false}") boolean mailEnabled) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.mail = mail;
        this.from = from;
        this.mailEnabled = mailEnabled;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public String register(@Valid @RequestBody Register request) {
        if (!mailEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification is not configured. Contact the administrator.");
        }

        String email = request.email().trim().toLowerCase();
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists. Please sign in.");
        }

        String token = UUID.randomUUID().toString();
        AppUser user = users.save(new AppUser(
                email, encoder.encode(request.password()), token, Instant.now().plus(Duration.ofMinutes(30))));

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(email);
            message.setSubject("Verify your FocusFlow AI account");
            message.setText("Your verification token is: " + token + ". It expires in 30 minutes.");
            mail.send(message);
        } catch (RuntimeException exception) {
            // Roll back the new account so a failed email delivery cannot strand an unverified user.
            users.delete(user);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not send the verification email. Please try again later.");
        }

        return "Account created. Check your email to verify it, then return here to sign in.";
    }

    @PostMapping("/verify")
    @Transactional
    public String verify(@RequestParam String token) {
        AppUser user = users.findByVerificationToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid verification token."));
        if (user.getVerificationExpiresAt() == null || user.getVerificationExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification token has expired. Request a new one.");
        }
        user.verify();
        return "Email verified. You can now sign in.";
    }

    @PostMapping("/login")
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse login(@Valid @RequestBody Login request) {
        String email = request.email().trim().toLowerCase();
        AppUser user = users.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        Instant now = Instant.now();
        if (user.isLockedAt(now)) {
            long seconds = Duration.between(now, user.getLockedUntil()).toSeconds();
            long minutes = Math.max(1, (seconds + 59) / 60);
            throw new ResponseStatusException(HttpStatus.LOCKED,
                    "Account temporarily locked after 5 failed sign-in attempts. Try again in approximately " + minutes + " minutes.");
        }

        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Please verify your email address before signing in.");
        }

        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.recordFailedLogin(now);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                throw new ResponseStatusException(HttpStatus.LOCKED,
                        "Too many failed sign-in attempts. This account is locked for 24 hours.");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid email or password. " + (MAX_FAILED_ATTEMPTS - attempts) + " attempts remaining before a 24-hour lock.");
        }

        user.recordSuccessfulLogin();
        return new AuthResponse(jwt.issue(user), "Bearer", 900);
    }
}
