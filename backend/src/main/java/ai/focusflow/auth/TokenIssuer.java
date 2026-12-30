package ai.focusflow.auth;

public interface TokenIssuer {
    record TokenClaims(String userId, int tokenVersion) {}

    String issue(AppUser user);

    TokenClaims parse(String token);

    long expiresInSeconds();
}
