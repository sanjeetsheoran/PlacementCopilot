package com.placementcopilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.entity.UserRole;
import com.placementcopilot.auth.repository.RoleRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndProfileIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void fullAuthLifecycleAndSecurityIsolationShouldWork() throws Exception {
        // 1. Validation error on weak password & missing name
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "A",
                                "email", "bad-email",
                                "password", "weak"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors").isArray());

        // 2. Successful registration
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Priya Verma",
                                "email", "priya.verma@example.com",
                                "password", "SecurePass123",
                                "collegeName", "IIIT Hyderabad",
                                "graduationYear", 2027,
                                "targetRole", "Backend Engineer"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(cookie().exists("pc_refresh_token"))
                .andExpect(cookie().httpOnly("pc_refresh_token", true))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.roles[0]").value("ROLE_STUDENT"))
                .andExpect(jsonPath("$.emailVerificationDispatch.deliveryMode").value("DEV_LOG_ONLY"))
                .andExpect(jsonPath("$.emailVerificationDispatch.deliveredViaExternalProvider").value(false))
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String accessToken = regJson.get("accessToken").asText();
        Cookie refreshCookie1 = regResult.getResponse().getCookie("pc_refresh_token");
        assertThat(refreshCookie1).isNotNull();

        // Extract verification token from dev preview URL and verify email
        String devVerifyUrl = regJson.get("emailVerificationDispatch").get("devPreviewUrl").asText();
        String verifyToken = devVerifyUrl.substring(devVerifyUrl.indexOf("token=") + 6);
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", verifyToken))))
                .andExpect(status().isOk());

        // 3. Duplicate email rejection
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Priya Duplicate",
                                "email", "PRIYA.VERMA@example.com",
                                "password", "SecurePass123"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_EMAIL"));

        // 4. Unauthorized access rejected on protected routes
        mockMvc.perform(get("/api/v1/users/me/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));

        // 5. Authenticated profile retrieval & update (strict user isolation)
        mockMvc.perform(get("/api/v1/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("priya.verma@example.com"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.collegeName").value("IIIT Hyderabad"));

        mockMvc.perform(put("/api/v1/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Priya S. Verma",
                                "dailyStudyMinutesTarget", 180,
                                "experienceLevel", "INTERN"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Priya S. Verma"))
                .andExpect(jsonPath("$.dailyStudyMinutesTarget").value(180))
                .andExpect(jsonPath("$.experienceLevel").value("INTERN"));

        // 6. Student blocked from admin endpoint (403 Forbidden)
        mockMvc.perform(get("/api/v1/admin/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        // 7. Refresh token rotation, CSRF origin protection & reuse detection
        // Untrusted cross-site Origin must be rejected (403 via CORS)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .cookie(refreshCookie1))
                .andExpect(status().isForbidden());

        // Cross-site Sec-Fetch-Site and untrusted Referer must be rejected by CookieCsrfOriginFilter
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("Sec-Fetch-Site", "cross-site")
                        .cookie(refreshCookie1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("CSRF_ORIGIN_REJECTED"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.REFERER, "https://evil.example.com/attack.html")
                        .cookie(refreshCookie1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("CSRF_ORIGIN_REJECTED"));

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .cookie(refreshCookie1))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("pc_refresh_token"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        Cookie refreshCookie2 = refreshResult.getResponse().getCookie("pc_refresh_token");
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // Replaying old refreshCookie1 must trigger reuse detection and revoke family
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("TOKEN_REVOKED"));

        // Even refreshCookie2 (same family) must now be revoked!
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie2))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("TOKEN_REVOKED"));

        // 8. Login + Forgot Password + Reset Password
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "priya.verma@example.com",
                                "password", "SecurePass123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        String loginAccessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();
        Cookie loginRefreshCookie = loginResult.getResponse().getCookie("pc_refresh_token");

        // Logout revokes access token JTI + refresh cookie
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAccessToken)
                        .cookie(loginRefreshCookie))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAccessToken))
                .andExpect(status().isUnauthorized());

        // Forgot & Reset Password flow
        MvcResult forgotResult = mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "priya.verma@example.com"))))
                .andExpect(status().isOk())
                .andReturn();
        String devResetUrl = objectMapper.readTree(forgotResult.getResponse().getContentAsString())
                .get("devPreviewUrl").asText();
        String resetToken = devResetUrl.substring(devResetUrl.indexOf("token=") + 6);

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", resetToken,
                                "newPassword", "NewSecurePass456"
                        ))))
                .andExpect(status().isOk());

        // Single-use enforcement: replaying used reset token must fail
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", resetToken,
                                "newPassword", "AnotherPass789"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("RESET_TOKEN_USED"));

        // Old password rejected, new password succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "priya.verma@example.com",
                                "password", "SecurePass123"
                        ))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "priya.verma@example.com",
                                "password", "NewSecurePass456"
                        ))))
                .andExpect(status().isOk());
    }

    @Test
    void adminRoleShouldAccessAdminEndpointAndStudentIsolationShouldHoldBetweenUsers() throws Exception {
        // Register student 1 and student 2
        MvcResult s1 = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Student One",
                                "email", "student.one@example.com",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String token1 = objectMapper.readTree(s1.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult s2 = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Student Two",
                                "email", "student.two@example.com",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String token2 = objectMapper.readTree(s2.getResponse().getContentAsString()).get("accessToken").asText();

        // Each student only sees their own profile
        mockMvc.perform(get("/api/v1/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student.one@example.com"));

        mockMvc.perform(get("/api/v1/users/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student.two@example.com"));

        // Seed an admin user directly in test DB and verify ROLE_ADMIN access
        User admin = new User();
        admin.setEmail("admin.test@example.com");
        admin.setFullName("Admin User");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123"));
        admin.setActive(true);
        admin.setEmailVerified(true);
        admin = userRepository.save(admin);

        Role adminRole = roleRepository.findByName(Role.ROLE_ADMIN).orElseThrow();
        UserRole ur = new UserRole();
        ur.setUser(admin);
        ur.setRole(adminRole);
        userRoleRepository.save(ur);

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin.test@example.com",
                                "password", "AdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/admin/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHORIZED"));
    }
}
