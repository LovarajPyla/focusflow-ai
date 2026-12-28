package ai.focusflow.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;

@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final String frontendUrl;

    public GoogleLoginSuccessHandler(UserRepository users, PasswordEncoder encoder, JwtService jwt,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        OAuth2User principal = (OAuth2User) authentication.getPrincipal();
        String subject = principal.getAttribute("sub");
        String email = principal.getAttribute("email");
        Boolean verified = principal.getAttribute("email_verified");

        if (subject == null || email == null || !Boolean.TRUE.equals(verified)) {
            response.sendRedirect(frontendUrl + "/#auth_error=google_email_not_verified");
            return;
        }

        final String verifiedEmail = email.trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByGoogleSubject(subject).orElseGet(() -> {
            AppUser existing = users.findByRecoveryEmailIgnoreCase(verifiedEmail).orElse(null);
            if (existing != null) {
                if (existing.getGoogleSubject() != null && !existing.getGoogleSubject().equals(subject)) {
                    throw new IllegalStateException("Google identity is already linked to another account.");
                }
                existing.linkGoogle(subject, verifiedEmail);
                return users.save(existing);
            }
            String username = "google_" + subject.substring(0, Math.min(20, subject.length()));
            AppUser created = new AppUser(username, encoder.encode(UUID.randomUUID().toString()), verifiedEmail);
            created.linkGoogle(subject, verifiedEmail);
            try {
                return users.saveAndFlush(created);
            } catch (DataIntegrityViolationException exception) {
                return users.findByGoogleSubject(subject)
                        .orElseThrow(() -> new IllegalStateException("Unable to create Google account.", exception));
            }
        });

        String token = jwt.issue(user);
        response.sendRedirect(frontendUrl + "/#access_token=" + token);
    }
}
