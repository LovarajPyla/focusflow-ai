package ai.focusflow.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(GoogleLoginSuccessHandler.class);

    private final GoogleOAuthAccountService accountService;
    private final OAuthCodeExchangeService codeExchangeService;
    private final String frontendUrl;

    public GoogleLoginSuccessHandler(
            GoogleOAuthAccountService accountService,
            OAuthCodeExchangeService codeExchangeService,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.accountService = accountService;
        this.codeExchangeService = codeExchangeService;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User principal = (OAuth2User) authentication.getPrincipal();
        try {
            AppUser user = accountService.authenticateOrCreateUser(
                    principal.getAttribute("sub"),
                    principal.getAttribute("email"),
                    principal.getAttribute("email_verified"));
            String code = codeExchangeService.createCode(user.getId());
            response.sendRedirect(frontendUrl + "/#oauth_code=" + code);
        } catch (GoogleOAuthAccountService.GoogleAuthException exception) {
            response.sendRedirect(frontendUrl + "/#auth_error=" + exception.getErrorCode());
        } catch (RuntimeException exception) {
            log.error("Unexpected error during Google OAuth sign-in", exception);
            response.sendRedirect(frontendUrl + "/#auth_error=google_sign_in_failed");
        }
    }
}
