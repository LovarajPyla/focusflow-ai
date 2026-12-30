package ai.focusflow.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpAuthEmailSender implements AuthEmailSender {
    private final JavaMailSender mailSender;
    private final String mailFrom;

    public SmtpAuthEmailSender(
            JavaMailSender mailSender,
            @Value("${app.mail-from:noreply@focusflow.local}") String mailFrom) {
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
    }

    @Override
    public void sendPasswordResetOtp(String recipientEmail, String otp) {
        sendPlainText(
                recipientEmail,
                "FocusFlow AI password reset code",
                "Your password reset code is " + otp
                        + ". It expires in 10 minutes. If you did not request this, ignore this email.");
    }

    @Override
    public void sendEmailVerificationOtp(String recipientEmail, String otp) {
        sendPlainText(
                recipientEmail,
                "Verify your FocusFlow AI email",
                "Your email verification code is " + otp
                        + ". It expires in 10 minutes. Enter this code in FocusFlow AI to verify your account.");
    }

    private void sendPlainText(String recipientEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(recipientEmail);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
