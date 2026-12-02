package com.placementcopilot.common.email;

public interface EmailService {

    EmailDispatchResult sendVerificationEmail(String recipientEmail, String fullName, String verificationLink);

    EmailDispatchResult sendPasswordResetEmail(String recipientEmail, String fullName, String resetLink);
}
