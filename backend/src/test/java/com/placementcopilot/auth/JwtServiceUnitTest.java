package com.placementcopilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placementcopilot.auth.service.JwtService;
import com.placementcopilot.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtServiceUnitTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("unit-test-secret-key-must-be-at-least-32-characters-long");
        props.getJwt().setIssuer("placementcopilot-api");
        props.getJwt().setAccessExpirySeconds(900);
        jwtService = new JwtService(props);
    }

    @Test
    void shouldGenerateAndValidateJwtClaims() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateAccessToken(userId, "student@example.com", List.of("ROLE_STUDENT"));

        Claims claims = jwtService.parseAndValidate(token);
        assertThat(jwtService.extractUserId(claims)).isEqualTo(userId);
        assertThat(claims.get("email", String.class)).isEqualTo("student@example.com");
        assertThat(jwtService.extractRoles(claims)).containsExactly("ROLE_STUDENT");
        assertThat(claims.getId()).isNotBlank();
    }

    @Test
    void shouldRejectTamperedJwt() {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateAccessToken(userId, "student@example.com", List.of("ROLE_STUDENT"));
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }
}
