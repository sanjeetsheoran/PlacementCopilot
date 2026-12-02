package com.placementcopilot.common.email;

import com.placementcopilot.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp")
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;

    public SmtpEmailService(JavaMailSender mailSender, AppProperties appProperties) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
    }

    @Override
    public EmailDispatchResult sendVerificationEmail(String recipientEmail, String fullName, String verificationLink) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(appProperties.getEmail().getFrom());
        message.setTo(recipientEmail);
        message.setSubject("Verify your PlacementCopilot email");
        message.setText("Hello " + fullName + ",\n\nPlease verify your email by visiting:\n" + verificationLink
                + "\n\nThis link expires in " + appProperties.getTokens().getEmailVerificationExpiryHours() + " hours.");
        mailSender.send(message);
        log.info("Verification email dispatched via SMTP to {}", recipientEmail);
        return new EmailDispatchResult(true, "SMTP", null);
    }

    @Override
    public EmailDispatchResult sendPasswordResetEmail(String recipientEmail, String fullName, String resetLink) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(appProperties.getEmail().getFrom());
        message.setTo(recipientEmail);
        message.setSubject("Reset your PlacementCopilot password");
        message.setText("Hello " + fullName + ",\n\nReset your password using this link:\n" + resetLink
                + "\n\nThis link expires in " + appProperties.getTokens().getPasswordResetExpiryMinutes() + " minutes.");
        mailSender.send(message);
        log.info("Password reset email dispatched via SMTP to {}", recipientEmail);
        return new EmailDispatchResult(true, "SMTP", null);
    }
}
