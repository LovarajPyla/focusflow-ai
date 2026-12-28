package ai.focusflow.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {
    public record Register(
            @NotBlank
            @Size(min = 3, max = 30)
            @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Use 3–30 letters, numbers, dots, underscores or hyphens.")
            String username,
            @NotBlank @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
            String password,
            @NotBlank String confirmPassword) {}

    public record Login(
            @NotBlank @Size(min = 3, max = 254) String username,
            @NotBlank String password) {}

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds) {}

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofHours(24);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public String register(@Valid @RequestBody Register request) {
        String username = request.username().trim().toLowerCase();
        if (!request.password().equals(request.confirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 UTF-8 bytes.");
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists. Please choose another username.");
        }

        try {
            users.saveAndFlush(new AppUser(username, encoder.encode(request.password())));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Username already exists. Please choose a different username.");
        }
        return "Account created successfully. Please sign in with your username and password.";
    }

    @PostMapping("/login")
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse login(@Valid @RequestBody Login request) {
        String username = request.username().trim().toLowerCase();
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
                throw new ResponseStatusException(HttpStatus.LOCKED,
                        "Five failed attempts. Your account is locked for 24 hours.");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid username or password. " + (MAX_FAILED_ATTEMPTS - attempts)
                            + " attempts remaining before a 24-hour lock.");
        }

        user.recordSuccessfulLogin();
        return new AuthResponse(jwt.issue(user), "Bearer", 900);
    }
}
