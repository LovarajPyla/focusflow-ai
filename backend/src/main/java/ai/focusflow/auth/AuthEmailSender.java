package ai.focusflow.auth;

public interface AuthEmailSender {
    void sendPasswordResetOtp(String recipientEmail, String otp);

    void sendEmailVerificationOtp(String recipientEmail, String otp);
}
