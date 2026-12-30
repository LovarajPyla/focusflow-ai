package ai.focusflow.auth;

import ai.focusflow.common.BusinessRuleException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_UTF8_BYTES = 72;

    public void validate(String password, String confirmPassword) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new BusinessRuleException("Password must contain at least " + MIN_LENGTH + " characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
            throw new BusinessRuleException("Password must be at most " + MAX_UTF8_BYTES + " UTF-8 bytes.");
        }
        if (!password.equals(confirmPassword)) {
            throw new BusinessRuleException("Passwords do not match.");
        }
    }
}
