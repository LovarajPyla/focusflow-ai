package ai.focusflow.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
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
    public record OAuthExchange(@NotBlank String code) {}
    public record ForgotPassword(@NotBlank @Email @Size(max = 254) String email) {}
    public record ResetPassword(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "Enter the six-digit code.") String otp,
            @NotBlank @Size(min = 8, max = 72) String newPassword,
            @NotBlank String confirmPassword) {}

    private final AuthService authService;
    private final RefreshCookieHelper cookieHelper;

    public AuthController(AuthService authService, RefreshCookieHelper cookieHelper) {
        this.authService = authService;
        this.cookieHelper = cookieHelper;
    }

    @GetMapping("/config")
    public Map<String, Boolean> authConfig() {
        return Map.of("googleEnabled", authService.isGoogleEnabled());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public String register(@Valid @RequestBody Register request, HttpServletRequest httpRequest) {
        return authService.register(
                request.username(), request.email(), request.password(), request.confirmPassword(), clientKey(httpRequest));
    }

    @PostMapping("/login")
    public AuthService.AuthTokens login(
            @Valid @RequestBody Login request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthService.AuthSession session = authService.login(
                request.username(), request.password(), clientKey(httpRequest));
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                cookieHelper.create(session.refreshToken().rawToken(), authService.refreshTokenTtl()).toString());
        return session.tokens();
    }

    @PostMapping("/refresh")
    public AuthService.AuthTokens refresh(
            @CookieValue(name = RefreshCookieHelper.COOKIE_NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        try {
            AuthService.AuthSession session = authService.refresh(refreshToken, clientKey(httpRequest));
            httpResponse.addHeader(
                    HttpHeaders.SET_COOKIE,
                    cookieHelper.create(session.refreshToken().rawToken(), authService.refreshTokenTtl()).toString());
            return session.tokens();
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.clear().toString());
            }
            throw exception;
        }
    }

    @PostMapping("/oauth/exchange")
    public AuthService.AuthTokens exchangeOAuthCode(
            @Valid @RequestBody OAuthExchange request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthService.AuthSession session = authService.exchangeOAuthCode(request.code(), clientKey(httpRequest));
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                cookieHelper.create(session.refreshToken().rawToken(), authService.refreshTokenTtl()).toString());
        return session.tokens();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = RefreshCookieHelper.COOKIE_NAME, required = false) String refreshToken,
            HttpServletResponse httpResponse) {
        authService.logout(refreshToken);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.clear().toString());
    }

    @PostMapping("/forgot-password")
    public String forgotPassword(@Valid @RequestBody ForgotPassword request, HttpServletRequest httpRequest) {
        return authService.forgotPassword(request.email(), clientKey(httpRequest));
    }

    @PostMapping("/reset-password")
    public String resetPassword(@Valid @RequestBody ResetPassword request, HttpServletRequest httpRequest) {
        return authService.resetPassword(
                request.email(), request.otp(), request.newPassword(), request.confirmPassword(), clientKey(httpRequest));
    }

    public record UpdateTimezone(@NotBlank @Size(max = 64) String timezone) {}
    public record ConfirmEmailVerification(
            @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "Enter the six-digit code.") String otp) {}

    @GetMapping("/me")
    public AuthService.UserProfile me(org.springframework.security.core.Authentication authentication) {
        return authService.profile(authentication.getName());
    }

    @org.springframework.web.bind.annotation.PatchMapping("/me/timezone")
    public AuthService.UserProfile updateTimezone(
            @Valid @RequestBody UpdateTimezone request,
            org.springframework.security.core.Authentication authentication) {
        return authService.updateTimezone(authentication.getName(), request.timezone());
    }

    @PostMapping("/verify-email/request")
    public String requestEmailVerification(
            org.springframework.security.core.Authentication authentication,
            HttpServletRequest httpRequest) {
        return authService.requestEmailVerification(authentication.getName(), clientKey(httpRequest));
    }

    @PostMapping("/verify-email/confirm")
    public AuthService.UserProfile confirmEmailVerification(
            @Valid @RequestBody ConfirmEmailVerification request,
            org.springframework.security.core.Authentication authentication,
            HttpServletRequest httpRequest) {
        return authService.confirmEmailVerification(authentication.getName(), request.otp(), clientKey(httpRequest));
    }

    private String clientKey(HttpServletRequest request) {
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }
}
