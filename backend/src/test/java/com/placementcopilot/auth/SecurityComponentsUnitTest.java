package com.placementcopilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placementcopilot.auth.service.JwtService;
import com.placementcopilot.common.email.DevLogEmailService;
import com.placementcopilot.common.email.EmailDispatchResult;
import com.placementcopilot.common.exception.RateLimitExceededException;
import com.placementcopilot.common.ratelimit.InMemoryRateLimitService;
import com.placementcopilot.config.AppProperties;
import io.jsonwebtoken.ExpiredJwtException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class SecurityComponentsUnitTest {

    @Test
    void devLogEmailServiceShouldSuppressPreviewUrlInProdProfile() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        DevLogEmailService service = new DevLogEmailService(prodEnv);

        EmailDispatchResult verifyResult = service.sendVerificationEmail(
                "user@example.com", "User", "https://app.example.com/verify-email?token=secret"
        );
        EmailDispatchResult resetResult = service.sendPasswordResetEmail(
                "user@example.com", "User", "https://app.example.com/reset-password?token=secret"
        );

        assertThat(verifyResult.deliveredViaExternalProvider()).isFalse();
        assertThat(verifyResult.deliveryMode()).isEqualTo("DEV_LOG_ONLY");
        assertThat(verifyResult.devPreviewUrl()).isNull();
        assertThat(resetResult.devPreviewUrl()).isNull();
    }

    @Test
    void inMemoryRateLimitServiceShouldEnforceWindowAndThrowRateLimitException() {
        InMemoryRateLimitService limiter = new InMemoryRateLimitService();
        limiter.checkAndConsume("test-key", 2, 60);
        limiter.checkAndConsume("test-key", 2, 60);

        assertThatThrownBy(() -> limiter.checkAndConsume("test-key", 2, 60))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isGreaterThanOrEqualTo(1L));
    }

    @Test
    void jwtServiceShouldRejectExpiredToken() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("unit-test-secret-key-must-be-at-least-32-characters-long");
        props.getJwt().setIssuer("placementcopilot-api");
        props.getJwt().setAccessExpirySeconds(-5);
        JwtService jwtService = new JwtService(props);

        String expiredToken = jwtService.generateAccessToken(
                UUID.randomUUID(), "student@example.com", List.of("ROLE_STUDENT")
        );

        assertThatThrownBy(() -> jwtService.parseAndValidate(expiredToken))
                .isInstanceOf(ExpiredJwtException.class);
    }
}
