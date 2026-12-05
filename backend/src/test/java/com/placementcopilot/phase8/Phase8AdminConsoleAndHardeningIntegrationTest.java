package com.placementcopilot.phase8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
class Phase8AdminConsoleAndHardeningIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String seedAdminAndLogin(String email) throws Exception {
        User admin = userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setEmail(email);
            u.setFullName("Phase 8 Platform Admin");
            u.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
            u.setActive(true);
            u.setEmailVerified(true);
            u = userRepository.save(u);
            Role adminRole = roleRepository.findByName(Role.ROLE_ADMIN).orElseThrow();
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(adminRole);
            userRoleRepository.save(ur);
            return u;
        });

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", admin.getEmail(),
                                "password", "AdminPass123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private record StudentCreds(String userId, String token) {}

    private StudentCreds registerStudent(String name, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return new StudentCreds(root.get("user").get("id").asText(), root.get("accessToken").asText());
    }

    @Test
    void adminEndpointsEnforceRbacRejectDagCyclesManageStudentsAndAiConfigsWithAuditLogs() throws Exception {
        // 1. Unauthenticated -> 401 and security headers verified
        mockMvc.perform(get("/api/v1/admin/students"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
        mockMvc.perform(get("/api/v1/admin/ai-configs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/analytics/platform")).andExpect(status().isUnauthorized());

        // 2. ROLE_STUDENT -> 403 Forbidden on all new Phase 8 & existing admin routes
        StudentCreds student = registerStudent("Phase8 Student", "phase8.student@example.com");
        mockMvc.perform(get("/api/v1/admin/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/ai-configs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/analytics/platform")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/admin/students/" + student.userId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false, "reason", "hack"))))
                .andExpect(status().isForbidden());

        String adminToken = seedAdminAndLogin("phase8.admin@example.com");

        // 3. Student directory listing, search, detail view, and audited deactivate -> reactivate
        mockMvc.perform(get("/api/v1/admin/students?search=phase8.student")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("phase8.student@example.com"))
                .andExpect(jsonPath("$.content[0].active").value(true));

        mockMvc.perform(get("/api/v1/admin/students/" + student.userId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("phase8.student@example.com"))
                .andExpect(jsonPath("$.tracks").isArray());

        mockMvc.perform(patch("/api/v1/admin/students/" + student.userId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "active", false,
                                "reason", "Policy violation audit verification"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Re-activate student cleanly
        mockMvc.perform(patch("/api/v1/admin/students/" + student.userId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "active", true,
                                "reason", "Review completed"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        // 4. Prerequisite DAG cycle detection (400 PREREQUISITE_CYCLE)
        MvcResult t1Res = mockMvc.perform(post("/api/v1/admin/topics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slug", "p8-dag-alpha-" + UUID.randomUUID().toString().substring(0, 6),
                                "title", "DAG Alpha",
                                "weight", 5,
                                "estimatedHours", 3,
                                "difficulty", "BEGINNER",
                                "domainAssignments", List.of()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String topicA = objectMapper.readTree(t1Res.getResponse().getContentAsString()).get("id").asText();

        MvcResult t2Res = mockMvc.perform(post("/api/v1/admin/topics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slug", "p8-dag-beta-" + UUID.randomUUID().toString().substring(0, 6),
                                "title", "DAG Beta",
                                "weight", 6,
                                "estimatedHours", 4,
                                "difficulty", "INTERMEDIATE",
                                "domainAssignments", List.of()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String topicB = objectMapper.readTree(t2Res.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/admin/prerequisites")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "topicId", topicA,
                                "prerequisiteTopicId", topicB
                        ))))
                .andExpect(status().isCreated());

        // Reverse edge creates a cycle -> 400 PREREQUISITE_CYCLE
        mockMvc.perform(post("/api/v1/admin/prerequisites")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "topicId", topicB,
                                "prerequisiteTopicId", topicA
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PREREQUISITE_CYCLE"));

        // 5. AI Config listing & live update (audited)
        mockMvc.perform(get("/api/v1/admin/ai-configs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].featureKey").exists());

        mockMvc.perform(put("/api/v1/admin/ai-configs/STUDY_ASSISTANT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "modelName", "gemini-2.5-flash",
                                "fallbackModelName", "gemini-2.0-flash",
                                "temperature", 0.45,
                                "maxOutputTokens", 3072,
                                "dailyUserLimit", 75,
                                "systemPromptOverride", "Emphasize concise complexity bounds.",
                                "enabled", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.featureKey").value("STUDY_ASSISTANT"))
                .andExpect(jsonPath("$.dailyUserLimit").value(75));

        // 6. Platform Analytics returns live DB counts
        mockMvc.perform(get("/api/v1/admin/analytics/platform")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").isNumber())
                .andExpect(jsonPath("$.totalDomains").isNumber())
                .andExpect(jsonPath("$.domainEnrollments").isArray())
                .andExpect(jsonPath("$.aiFeatureUsage").isArray());

        // 7. Audit Logs confirm before/after JSON snapshots for both student status and AI config mutations
        MvcResult auditStudentRes = mockMvc.perform(get("/api/v1/admin/audit-logs?action=DEACTIVATE_STUDENT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].entityType").value("USER"))
                .andReturn();
        JsonNode firstStudentAudit = objectMapper.readTree(auditStudentRes.getResponse().getContentAsString())
                .get("content").get(0);
        assertThat(firstStudentAudit.get("beforeState").asText()).contains("\"active\":true");
        assertThat(firstStudentAudit.get("afterState").asText()).contains("\"active\":false");

        MvcResult auditAiRes = mockMvc.perform(get("/api/v1/admin/audit-logs?action=UPDATE_AI_CONFIG")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].entityType").value("AI_CONFIG"))
                .andReturn();
        JsonNode firstAiAudit = objectMapper.readTree(auditAiRes.getResponse().getContentAsString())
                .get("content").get(0);
        assertThat(firstAiAudit.get("beforeState").asText()).contains("STUDY_ASSISTANT");
        assertThat(firstAiAudit.get("afterState").asText()).contains("\"dailyUserLimit\":75");
    }
}
