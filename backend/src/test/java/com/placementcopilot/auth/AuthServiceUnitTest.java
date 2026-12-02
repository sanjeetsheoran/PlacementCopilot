package com.placementcopilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placementcopilot.auth.dto.LoginRequest;
import com.placementcopilot.auth.dto.RegisterRequest;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.repository.EmailVerificationTokenRepository;
import com.placementcopilot.auth.repository.PasswordResetTokenRepository;
import com.placementcopilot.auth.repository.RefreshTokenRepository;
import com.placementcopilot.auth.repository.RoleRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import com.placementcopilot.auth.service.AuthService;
import com.placementcopilot.auth.service.CookieService;
import com.placementcopilot.auth.service.InMemoryTokenRevocationService;
import com.placementcopilot.auth.service.JwtService;
import com.placementcopilot.auth.service.TokenRevocationService;
import com.placementcopilot.common.email.EmailDispatchResult;
import com.placementcopilot.common.email.EmailService;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.UnauthorizedException;
import com.placementcopilot.config.AppProperties;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.user.service.StudentProfileService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock private StudentProfileService studentProfileService;
    @Mock private DomainEnrollmentService domainEnrollmentService;
    @Mock private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("unit-test-secret-key-must-be-at-least-32-characters-long");
        JwtService jwtService = new JwtService(props);
        CookieService cookieService = new CookieService(props);
        TokenRevocationService revocationService = new InMemoryTokenRevocationService();

        authService = new AuthService(
                userRepository,
                roleRepository,
                userRoleRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                emailVerificationTokenRepository,
                studentProfileService,
                domainEnrollmentService,
                passwordEncoder,
                jwtService,
                cookieService,
                revocationService,
                emailService,
                props
        );
    }

    @Test
    void registerShouldHashPasswordWithBcryptAndAssignStudentRoleOnly() {
        RegisterRequest req = new RegisterRequest(
                "Aarav Sharma",
                "Aarav@Example.com",
                "StrongPass123",
                "NIT Delhi",
                "B.Tech",
                2027,
                "Java Backend Engineer"
        );
        Role studentRole = new Role();
        studentRole.setId(UUID.randomUUID());
        studentRole.setName(Role.ROLE_STUDENT);

        when(userRepository.existsByEmailIgnoreCase("aarav@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(roleRepository.findByName(Role.ROLE_STUDENT)).thenReturn(Optional.of(studentRole));
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailService.sendVerificationEmail(anyString(), anyString(), anyString()))
                .thenReturn(new EmailDispatchResult(false, "DEV_LOG_ONLY", null));

        var response = authService.register(req, new MockHttpServletRequest(), new MockHttpServletResponse());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();

        assertThat(saved.getEmail()).isEqualTo("aarav@example.com");
        assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass123");
        assertThat(passwordEncoder.matches("StrongPass123", saved.getPasswordHash())).isTrue();
        assertThat(response.user().roles()).containsExactly(Role.ROLE_STUDENT);
    }

    @Test
    void registerShouldRejectDuplicateEmail() {
        RegisterRequest req = new RegisterRequest(
                "Dup User", "dup@example.com", "StrongPass123", null, null, null, null
        );
        when(userRepository.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req, new MockHttpServletRequest(), new MockHttpServletResponse()))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginShouldRejectInvalidPassword() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("student@example.com");
        user.setPasswordHash(passwordEncoder.encode("CorrectPass123"));
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("student@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("student@example.com", "WrongPass123"),
                mock(jakarta.servlet.http.HttpServletRequest.class),
                new MockHttpServletResponse()
        )).isInstanceOf(UnauthorizedException.class);
    }
}
