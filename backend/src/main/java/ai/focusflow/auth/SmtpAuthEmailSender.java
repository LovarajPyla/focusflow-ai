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
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(recipientEmail);
        message.setSubject("FocusFlow AI password reset code");
        message.setText("Your password reset code is " + otp
                + ". It expires in 10 minutes. If you did not request this, ignore this email.");
        mailSender.send(message);
    }
}
