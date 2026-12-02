package com.placementcopilot.auth.controller;

import com.placementcopilot.auth.dto.AuthResponse;
import com.placementcopilot.auth.dto.ChangePasswordRequest;
import com.placementcopilot.auth.dto.EmailActionResponse;
import com.placementcopilot.auth.dto.ForgotPasswordRequest;
import com.placementcopilot.auth.dto.LoginRequest;
import com.placementcopilot.auth.dto.RegisterRequest;
import com.placementcopilot.auth.dto.ResetPasswordRequest;
import com.placementcopilot.auth.dto.UserSummaryDto;
import com.placementcopilot.auth.dto.VerifyEmailRequest;
import com.placementcopilot.auth.service.AuthService;
import com.placementcopilot.common.dto.ApiMessageResponse;
import com.placementcopilot.common.ratelimit.RateLimitService;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, login, refresh, logout, password reset, and email verification")
public class AuthController {

    private final AuthService authService;
    private final RateLimitService rateLimitService;

    public AuthController(AuthService authService, RateLimitService rateLimitService) {
        this.authService = authService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new student account")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimitService.checkAndConsume("rl:auth:register:" + clientIp(httpRequest), 20, 60);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.register(request, httpRequest, httpResponse));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimitService.checkAndConsume("rl:auth:login:" + clientIp(httpRequest), 20, 60);
        return ResponseEntity.ok(authService.login(request, httpRequest, httpResponse));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate HttpOnly refresh token and obtain a new JWT access token")
    public ResponseEntity<AuthResponse> refresh(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimitService.checkAndConsume("rl:auth:refresh:" + clientIp(httpRequest), 30, 60);
        return ResponseEntity.ok(authService.refresh(httpRequest, httpResponse));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout and revoke refresh cookie + current access token")
    public ResponseEntity<Void> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        authService.logout(httpRequest, httpResponse, authorizationHeader);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset link")
    public ResponseEntity<EmailActionResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimitService.checkAndConsume("rl:auth:forgot:" + clientIp(httpRequest), 10, 60);
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Complete password reset with reset token")
    public ResponseEntity<ApiMessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimitService.checkAndConsume("rl:auth:reset:" + clientIp(httpRequest), 10, 60);
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiMessageResponse.of("Password has been reset successfully."));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for authenticated user")
    public ResponseEntity<ApiMessageResponse> changePassword(
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authService.changePassword(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiMessageResponse.of("Password changed successfully."));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify email address using verification token")
    public ResponseEntity<ApiMessageResponse> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimitService.checkAndConsume("rl:auth:verify:" + clientIp(httpRequest), 15, 60);
        authService.verifyEmail(request);
        return ResponseEntity.ok(ApiMessageResponse.of("Email verified successfully."));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend verification email for authenticated user")
    public ResponseEntity<EmailActionResponse> resendVerification(HttpServletRequest httpRequest) {
        rateLimitService.checkAndConsume("rl:auth:resend:" + SecurityUtils.getCurrentUserId(), 5, 60);
        return ResponseEntity.ok(authService.resendVerification(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated account summary")
    public ResponseEntity<UserSummaryDto> getCurrentUser() {
        return ResponseEntity.ok(authService.getCurrentUserSummary(SecurityUtils.getCurrentUserId()));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
