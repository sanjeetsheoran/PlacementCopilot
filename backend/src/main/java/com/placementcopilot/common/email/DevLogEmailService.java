package com.placementcopilot.common.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

/**
 * Safe development-mode email provider used when SMTP credentials are unavailable.
 * Never claims external delivery occurred and suppresses sensitive links in production profiles.
 */
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "log", matchIfMissing = true)
public class DevLogEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(DevLogEmailService.class);

    private final Environment environment;

    public DevLogEmailService(Environment environment) {
        this.environment = environment;
    }

    @Override
    public EmailDispatchResult sendVerificationEmail(String recipientEmail, String fullName, String verificationLink) {
        boolean devOrTest = environment.acceptsProfiles(Profiles.of("dev", "test"));
        if (devOrTest) {
            log.info("[DEV_LOG_ONLY] Email verification link generated for {}: {}", recipientEmail, verificationLink);
            return new EmailDispatchResult(false, "DEV_LOG_ONLY", verificationLink);
        }
        log.warn("[DEV_LOG_ONLY] Email provider is set to 'log' outside dev/test; verification email was NOT sent to {}", recipientEmail);
        return new EmailDispatchResult(false, "DEV_LOG_ONLY", null);
    }

    @Override
    public EmailDispatchResult sendPasswordResetEmail(String recipientEmail, String fullName, String resetLink) {
        boolean devOrTest = environment.acceptsProfiles(Profiles.of("dev", "test"));
        if (devOrTest) {
            log.info("[DEV_LOG_ONLY] Password reset link generated for {}: {}", recipientEmail, resetLink);
            return new EmailDispatchResult(false, "DEV_LOG_ONLY", resetLink);
        }
        log.warn("[DEV_LOG_ONLY] Email provider is set to 'log' outside dev/test; password reset email was NOT sent to {}", recipientEmail);
        return new EmailDispatchResult(false, "DEV_LOG_ONLY", null);
    }
}
