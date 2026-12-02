package com.placementcopilot.auth.service;

import com.placementcopilot.auth.dto.AuthResponse;
import com.placementcopilot.auth.dto.ChangePasswordRequest;
import com.placementcopilot.auth.dto.EmailActionResponse;
import com.placementcopilot.auth.dto.ForgotPasswordRequest;
import com.placementcopilot.auth.dto.LoginRequest;
import com.placementcopilot.auth.dto.RegisterRequest;
import com.placementcopilot.auth.dto.ResetPasswordRequest;
import com.placementcopilot.auth.dto.UserSummaryDto;
import com.placementcopilot.auth.dto.VerifyEmailRequest;
import com.placementcopilot.auth.entity.EmailVerificationToken;
import com.placementcopilot.auth.entity.PasswordResetToken;
import com.placementcopilot.auth.entity.RefreshToken;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.entity.UserRole;
import com.placementcopilot.auth.repository.EmailVerificationTokenRepository;
import com.placementcopilot.auth.repository.PasswordResetTokenRepository;
import com.placementcopilot.auth.repository.RefreshTokenRepository;
import com.placementcopilot.auth.repository.RoleRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import com.placementcopilot.common.email.EmailDispatchResult;
import com.placementcopilot.common.email.EmailService;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ForbiddenException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.common.exception.UnauthorizedException;
import com.placementcopilot.common.security.TokenHashUtils;
import com.placementcopilot.config.AppProperties;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.user.service.StudentProfileService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final StudentProfileService studentProfileService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CookieService cookieService;
    private final TokenRevocationService tokenRevocationService;
    private final EmailService emailService;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            StudentProfileService studentProfileService,
            DomainEnrollmentService domainEnrollmentService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CookieService cookieService,
            TokenRevocationService tokenRevocationService,
            EmailService emailService,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.studentProfileService = studentProfileService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.cookieService = cookieService;
        this.tokenRevocationService = tokenRevocationService;
        this.emailService = emailService;
        this.appProperties = appProperties;
    }

    @Transactional
    public AuthResponse register(
            RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("DUPLICATE_EMAIL", "An account with this email already exists");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setActive(true);
        user.setEmailVerified(false);
        user = userRepository.save(user);

        Role studentRole = roleRepository.findByName(Role.ROLE_STUDENT)
                .orElseThrow(() -> new IllegalStateException("System role ROLE_STUDENT is missing"));

        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(studentRole);
        userRoleRepository.save(userRole);

        studentProfileService.createDefaultProfile(
                user.getId(),
                request.collegeName(),
                request.degree(),
                request.graduationYear(),
                request.targetRole()
        );
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(user.getId());

        EmailDispatchResult verificationDispatch = createAndDispatchVerification(user);

        List<String> roles = List.of(Role.ROLE_STUDENT);
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);
        issueRefreshToken(user, UUID.randomUUID(), httpRequest, httpResponse);

        log.info("Registered new student account userId={}", user.getId());
        return new AuthResponse(
                accessToken,
                "Bearer",
                appProperties.getJwt().getAccessExpirySeconds(),
                toUserSummary(user, roles),
                verificationDispatch
        );
    }

    @Transactional
    public AuthResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password");
        }

        if (!user.isActive()) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "This account has been deactivated");
        }

        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);
        issueRefreshToken(user, UUID.randomUUID(), httpRequest, httpResponse);

        log.info("User authenticated userId={}", user.getId());
        return new AuthResponse(
                accessToken,
                "Bearer",
                appProperties.getJwt().getAccessExpirySeconds(),
                toUserSummary(user, roles),
                null
        );
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String rawRefreshToken = cookieService.extractRefreshToken(httpRequest)
                .orElseThrow(() -> new UnauthorizedException("MISSING_REFRESH_TOKEN", "Refresh token is required"));

        String tokenHash = TokenHashUtils.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> {
                    cookieService.clearRefreshTokenCookie(httpResponse);
                    return new UnauthorizedException("INVALID_REFRESH_TOKEN", "Invalid refresh token");
                });

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Token reuse detected: revoke the entire token family immediately
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            cookieService.clearRefreshTokenCookie(httpResponse);
            log.warn("Refresh token reuse detected for userId={}, familyId={}. Family revoked.",
                    existing.getUser().getId(), existing.getFamilyId());
            throw new UnauthorizedException("TOKEN_REVOKED", "Refresh token has been revoked");
        }

        if (existing.isExpired()) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            cookieService.clearRefreshTokenCookie(httpResponse);
            throw new UnauthorizedException("TOKEN_EXPIRED", "Refresh token has expired");
        }

        User user = existing.getUser();
        if (!user.isActive()) {
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            cookieService.clearRefreshTokenCookie(httpResponse);
            throw new ForbiddenException("ACCOUNT_DISABLED", "This account has been deactivated");
        }

        RefreshToken rotated = issueRefreshToken(user, existing.getFamilyId(), httpRequest, httpResponse);
        existing.setRevokedAt(now);
        existing.setReplacedByTokenId(rotated.getId());
        refreshTokenRepository.save(existing);

        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        String newAccessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roles);

        return new AuthResponse(
                newAccessToken,
                "Bearer",
                appProperties.getJwt().getAccessExpirySeconds(),
                toUserSummary(user, roles),
                null
        );
    }

    @Transactional
    public void logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            String authorizationHeader
    ) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String rawJwt = authorizationHeader.substring(7).trim();
            try {
                Claims claims = jwtService.parseAndValidate(rawJwt);
                if (claims.getId() != null && claims.getExpiration() != null) {
                    tokenRevocationService.revoke(claims.getId(), claims.getExpiration().toInstant());
                }
            } catch (Exception ignored) {
                // Expired or malformed access tokens do not block logout
            }
        }

        cookieService.extractRefreshToken(httpRequest).ifPresent(rawToken -> {
            String hash = TokenHashUtils.sha256Hex(rawToken);
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
                if (!rt.isRevoked()) {
                    rt.setRevokedAt(Instant.now());
                    refreshTokenRepository.save(rt);
                }
            });
        });

        cookieService.clearRefreshTokenCookie(httpResponse);
    }

    @Transactional
    public EmailActionResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        var userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);

        if (userOpt.isPresent() && userOpt.get().isActive()) {
            User user = userOpt.get();
            Instant now = Instant.now();
            passwordResetTokenRepository.invalidateOutstandingForUser(user.getId(), now);

            String rawToken = TokenHashUtils.generateOpaqueToken();
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
            resetToken.setExpiresAt(now.plus(appProperties.getTokens().getPasswordResetExpiryMinutes(), ChronoUnit.MINUTES));
            passwordResetTokenRepository.save(resetToken);

            String resetLink = buildFrontendUrl("/reset-password?token=" + urlEncode(rawToken));
            EmailDispatchResult dispatch = emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), resetLink);
            String message = dispatch.deliveredViaExternalProvider()
                    ? "If an active account matches that email, password reset instructions have been sent."
                    : "Password reset token generated in development log mode (no external email was sent).";
            return new EmailActionResponse(
                    message,
                    dispatch.deliveredViaExternalProvider(),
                    dispatch.deliveryMode(),
                    dispatch.devPreviewUrl()
            );
        }

        boolean smtpMode = "smtp".equalsIgnoreCase(appProperties.getEmail().getProvider());
        return new EmailActionResponse(
                smtpMode
                        ? "If an active account matches that email, password reset instructions have been sent."
                        : "If an active account matches that email, password reset instructions have been processed in development mode.",
                false,
                smtpMode ? "SMTP" : "DEV_LOG_ONLY",
                null
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String hash = TokenHashUtils.sha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BadRequestException("INVALID_RESET_TOKEN", "Password reset token is invalid"));

        if (resetToken.isUsed()) {
            throw new BadRequestException("RESET_TOKEN_USED", "Password reset token has already been used");
        }
        if (resetToken.isExpired()) {
            throw new BadRequestException("RESET_TOKEN_EXPIRED", "Password reset token has expired");
        }

        Instant now = Instant.now();
        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);

        refreshTokenRepository.revokeAllForUser(user.getId(), now);
        log.info("Password reset completed for userId={}", user.getId());
    }

    @Transactional
    public void changePassword(UUID currentUserId, ChangePasswordRequest request) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("INVALID_CURRENT_PASSWORD", "Current password is incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        log.info("Password changed for userId={}", user.getId());
    }

    @Transactional
    public void verifyEmail(VerifyEmailRequest request) {
        String hash = TokenHashUtils.sha256Hex(request.token().trim());
        EmailVerificationToken token = emailVerificationTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BadRequestException("INVALID_VERIFICATION_TOKEN", "Verification token is invalid"));

        if (token.isVerified()) {
            throw new BadRequestException("VERIFICATION_TOKEN_USED", "Verification token has already been used");
        }
        if (token.isExpired()) {
            throw new BadRequestException("VERIFICATION_TOKEN_EXPIRED", "Verification token has expired");
        }

        Instant now = Instant.now();
        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);

        token.setVerifiedAt(now);
        emailVerificationTokenRepository.save(token);
        log.info("Email verified for userId={}", user.getId());
    }

    @Transactional
    public EmailActionResponse resendVerification(UUID currentUserId) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.isEmailVerified()) {
            return new EmailActionResponse("Email address is already verified.", false, "NONE", null);
        }

        emailVerificationTokenRepository.invalidateOutstandingForUser(user.getId(), Instant.now());
        EmailDispatchResult dispatch = createAndDispatchVerification(user);
        String msg = dispatch.deliveredViaExternalProvider()
                ? "Verification email has been sent."
                : "Verification token generated in development log mode (no external email was sent).";
        return new EmailActionResponse(
                msg,
                dispatch.deliveredViaExternalProvider(),
                dispatch.deliveryMode(),
                dispatch.devPreviewUrl()
        );
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getCurrentUserSummary(UUID currentUserId) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        return toUserSummary(user, roles);
    }

    private EmailDispatchResult createAndDispatchVerification(User user) {
        Instant now = Instant.now();
        String rawToken = TokenHashUtils.generateOpaqueToken();

        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUser(user);
        verificationToken.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        verificationToken.setExpiresAt(now.plus(appProperties.getTokens().getEmailVerificationExpiryHours(), ChronoUnit.HOURS));
        emailVerificationTokenRepository.save(verificationToken);

        String verificationLink = buildFrontendUrl("/verify-email?token=" + urlEncode(rawToken));
        return emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), verificationLink);
    }

    private RefreshToken issueRefreshToken(
            User user,
            UUID familyId,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String rawToken = TokenHashUtils.generateOpaqueToken();
        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        rt.setFamilyId(familyId);
        rt.setExpiresAt(Instant.now().plusSeconds(appProperties.getJwt().getRefreshExpirySeconds()));
        rt.setUserAgent(truncate(httpRequest.getHeader("User-Agent"), 500));
        rt.setIpAddress(truncate(extractClientIp(httpRequest), 45));
        rt = refreshTokenRepository.save(rt);

        cookieService.attachRefreshTokenCookie(httpResponse, rawToken);
        return rt;
    }

    private UserSummaryDto toUserSummary(User user, List<String> roles) {
        return new UserSummaryDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                roles,
                user.isActive(),
                user.isEmailVerified(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String buildFrontendUrl(String pathAndQuery) {
        String base = appProperties.getFrontendUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + pathAndQuery;
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
