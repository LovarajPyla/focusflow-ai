package ai.focusflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class GoogleOAuthAccountServiceTest {
    private UserRepository users;
    private PasswordEncoder encoder;
    private TokenIssuer tokenIssuer;
    private GoogleOAuthAccountService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        encoder = new BCryptPasswordEncoder();
        tokenIssuer = mock(TokenIssuer.class);
        when(tokenIssuer.issue(any(AppUser.class))).thenReturn("jwt-token");
        service = new GoogleOAuthAccountService(users, encoder, tokenIssuer);
    }

    @Test
    void refusesAutoLinkOntoUnverifiedLocalAccount() {
        AppUser unverifiedLocal = new AppUser("attacker", "hash", "victim@example.com", false);
        when(users.findByGoogleSubject("sub-123")).thenReturn(Optional.empty());
        when(users.findByRecoveryEmailIgnoreCase("victim@example.com")).thenReturn(Optional.of(unverifiedLocal));

        assertThatThrownBy(() -> service.authenticateOrCreate("sub-123", "Victim@example.com", true))
                .isInstanceOf(GoogleOAuthAccountService.GoogleAuthException.class)
                .extracting("errorCode")
                .isEqualTo("account_email_unverified");
    }

    @Test
    void linksVerifiedAccountAndClearsLockout() {
        AppUser verified = new AppUser("alice", "hash", "alice@example.com", true);
        verified.recordFailedLogin(java.time.Instant.now());
        when(users.findByGoogleSubject("sub-123")).thenReturn(Optional.empty());
        when(users.findByRecoveryEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(verified));
        when(users.save(verified)).thenReturn(verified);

        String token = service.authenticateOrCreate("sub-123", "alice@example.com", true);

        assertThat(token).isEqualTo("jwt-token");
        assertThat(verified.getGoogleSubject()).isEqualTo("sub-123");
        assertThat(verified.getFailedLoginAttempts()).isZero();
        verify(users).save(verified);
    }

    @Test
    void createsNewGoogleAccountWithHashedUniqueUsername() {
        String longSub1 = "123456789012345678901";
        when(users.findByGoogleSubject(longSub1)).thenReturn(Optional.empty());
        when(users.findByRecoveryEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());
        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        String token = service.authenticateOrCreate(longSub1, "new@example.com", true);

        assertThat(token).isEqualTo("jwt-token");
    }

    @Test
    void rejectsUnverifiedGoogleEmail() {
        assertThatThrownBy(() -> service.authenticateOrCreate("sub-123", "alice@example.com", false))
                .isInstanceOf(GoogleOAuthAccountService.GoogleAuthException.class)
                .extracting("errorCode")
                .isEqualTo("google_email_not_verified");
    }
}
