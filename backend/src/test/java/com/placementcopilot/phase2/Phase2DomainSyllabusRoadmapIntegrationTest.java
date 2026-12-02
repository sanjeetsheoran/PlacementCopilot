package com.placementcopilot.phase2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class Phase2DomainSyllabusRoadmapIntegrationTest {

    private static final String COMMON_FOUNDATION_ID = "20000000-0000-0000-0000-000000000001";
    private static final String JAVA_BACKEND_ID = "20000000-0000-0000-0000-000000000002";
    private static final String FULL_STACK_ID = "20000000-0000-0000-0000-000000000004";

    private static final String TOPIC_OOP_ID = "30000000-0000-0000-0000-000000000001";
    private static final String TOPIC_DSA_ID = "30000000-0000-0000-0000-000000000002";
    private static final String TOPIC_SQL_ID = "30000000-0000-0000-0000-000000000004";
    private static final String TOPIC_JAVA_CORE_ID = "30000000-0000-0000-0000-000000000007";
    private static final String TOPIC_SPRING_BOOT_ID = "30000000-0000-0000-0000-000000000008";

    private static final String SUBTOPIC_OOP_1 = "50000000-0000-0000-0000-000000000101";
    private static final String SUBTOPIC_OOP_2 = "50000000-0000-0000-0000-000000000102";
    private static final String SUBTOPIC_OOP_3 = "50000000-0000-0000-0000-000000000103";
    private static final String SUBTOPIC_OOP_4 = "50000000-0000-0000-0000-000000000104";
    private static final String SUBTOPIC_DSA_1 = "50000000-0000-0000-0000-000000000201";

    private static final String PUBLISHED_VERSION_V1 = "10000000-0000-0000-0000-000000000001";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String registerStudent(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String createAndLoginAdmin(String email) throws Exception {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            User admin = new User();
            admin.setEmail(email);
            admin.setFullName("Syllabus Admin");
            admin.setPasswordHash(passwordEncoder.encode("AdminPass123"));
            admin.setActive(true);
            admin.setEmailVerified(true);
            admin = userRepository.save(admin);

            Role adminRole = roleRepository.findByName(Role.ROLE_ADMIN).orElseThrow();
            UserRole ur = new UserRole();
            ur.setUser(admin);
            ur.setRole(adminRole);
            userRoleRepository.save(ur);
        }

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "AdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void domainSelectionCommonFoundationAndSharedTopicProgressShouldWork() throws Exception {
        String student1Token = registerStudent("Rohan Mehta", "rohan.phase2@example.com");
        String student2Token = registerStudent("Sneha Nair", "sneha.phase2@example.com");

        // 1. Domain listing returns all 8 active seeded domains
        MvcResult domainsRes = mockMvc.perform(get("/api/v1/domains")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andReturn();
        JsonNode domainsJson = objectMapper.readTree(domainsRes.getResponse().getContentAsString());
        assertThat(domainsJson.get(0).get("slug").asText()).isEqualTo("common-foundation");
        assertThat(domainsJson.get(0).get("mandatory").asBoolean()).isTrue();

        // 2. Common Foundation is automatically enrolled on registration
        mockMvc.perform(get("/api/v1/domains/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("common-foundation"))
                .andExpect(jsonPath("$[0].mandatory").value(true));

        // 3. Attempting to remove Common Foundation is rejected
        mockMvc.perform(delete("/api/v1/domains/me/" + COMMON_FOUNDATION_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MANDATORY_DOMAIN_LOCKED"));

        // 4. Accessing an unenrolled track queue returns 403 FORBIDDEN
        mockMvc.perform(get("/api/v1/roadmap/tracks/" + JAVA_BACKEND_ID + "/queue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("DOMAIN_NOT_ENROLLED"));

        // Regression: null element inside selectedDomainIds must yield 400 VALIDATION_ERROR (not 500)
        mockMvc.perform(patch("/api/v1/users/me/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selectedDomainIds\":[null]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        // 5. Enroll multiple domains via onboarding + add domain + duplicate rejection
        mockMvc.perform(patch("/api/v1/users/me/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "selectedDomainIds", List.of(JAVA_BACKEND_ID),
                                "targetRole", "Java Backend Developer",
                                "dailyStudyMinutesTarget", 150
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.enrolledDomains.length()").value(2));

        // Duplicate enrollment rejected with 409
        mockMvc.perform(post("/api/v1/domains/me/" + JAVA_BACKEND_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_DOMAIN_ENROLLMENT"));

        // Add Full Stack Development later
        mockMvc.perform(post("/api/v1/domains/me/" + FULL_STACK_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("full-stack-development"));

        // 6. Verify Prerequisite Locking: DSA requires OOP (locked initially)
        mockMvc.perform(patch("/api/v1/progress/subtopics/" + SUBTOPIC_DSA_1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TOPIC_LOCKED"));

        mockMvc.perform(patch("/api/v1/progress/topics/" + TOPIC_DSA_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TOPIC_LOCKED"));

        // Inspect locked topic detail explanation
        mockMvc.perform(get("/api/v1/roadmap/topics/" + TOPIC_DSA_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibilityStatus").value("LOCKED"))
                .andExpect(jsonPath("$.blockingPrerequisites[0].topicId").value(TOPIC_OOP_ID))
                .andExpect(jsonPath("$.lockExplanation").isNotEmpty());

        // 7. Subtopic completion -> IN_PROGRESS -> AUTO_SUBTOPICS completion of OOP
        mockMvc.perform(patch("/api/v1/progress/subtopics/" + SUBTOPIC_OOP_1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.completedSubtopicsCount").value(1))
                .andExpect(jsonPath("$.totalSubtopicsCount").value(4));

        // Complete remaining 3 subtopics of OOP
        for (String subId : List.of(SUBTOPIC_OOP_2, SUBTOPIC_OOP_3, SUBTOPIC_OOP_4)) {
            mockMvc.perform(patch("/api/v1/progress/subtopics/" + subId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                    .andExpect(status().isOk());
        }

        // OOP is now COMPLETED across Common Foundation, Java Backend, and Full Stack; DSA is UNLOCKED!
        MvcResult cfQueueRes = mockMvc.perform(get("/api/v1/roadmap/tracks/" + COMMON_FOUNDATION_ID + "/queue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode cfQueue = objectMapper.readTree(cfQueueRes.getResponse().getContentAsString());
        JsonNode dsaItem = null;
        for (JsonNode item : cfQueue.get("queueItems")) {
            if (TOPIC_DSA_ID.equals(item.get("topicId").asText())) {
                dsaItem = item;
            }
        }
        assertThat(dsaItem).isNotNull();
        assertThat(dsaItem.get("eligibilityStatus").asText()).isEqualTo("UNLOCKED");

        // Java Backend also sees OOP as COMPLETED (canonical shared topic, zero duplication)
        mockMvc.perform(get("/api/v1/roadmap/tracks/" + JAVA_BACKEND_ID + "/queue?status=COMPLETED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queueItems[0].topicId").value(TOPIC_OOP_ID))
                .andExpect(jsonPath("$.queueItems[0].completionSource").value("AUTO_SUBTOPICS"));

        // 8. Reopening a subtopic reverts OOP to IN_PROGRESS and re-locks DSA!
        mockMvc.perform(patch("/api/v1/progress/subtopics/" + SUBTOPIC_OOP_4)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicStatus").value("IN_PROGRESS"));

        mockMvc.perform(get("/api/v1/roadmap/topics/" + TOPIC_DSA_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibilityStatus").value("LOCKED"));

        // 9. Manual main topic completion marks all subtopics complete (MANUAL_TOPIC)
        mockMvc.perform(patch("/api/v1/progress/topics/" + TOPIC_OOP_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "completed", true,
                                "notes", "Reviewed SOLID and polymorphism examples"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completionSource").value("MANUAL_TOPIC"))
                .andExpect(jsonPath("$.affectedSubtopicIds.length()").value(4));

        // 10. Completed Vault shows deduplicated canonical topic with shared domain badges + revision notes
        mockMvc.perform(patch("/api/v1/progress/topics/" + TOPIC_OOP_ID + "/notes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "notes", "Updated vault revision note: composition over inheritance"
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/roadmap/vault?search=composition")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].topicId").value(TOPIC_OOP_ID))
                .andExpect(jsonPath("$.content[0].domains.length()").value(3));

        // 11. Removing an optional domain preserves canonical topic progress
        mockMvc.perform(delete("/api/v1/domains/me/" + FULL_STACK_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/roadmap/vault")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // 12. Student data isolation: Student 2 has 0% readiness and empty vault
        mockMvc.perform(get("/api/v1/progress/readiness")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedUniqueTopicsCount").value(0))
                .andExpect(jsonPath("$.overallReadinessPercent").value(0.0));

        mockMvc.perform(get("/api/v1/roadmap/vault")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // 13. Deduplicated overall readiness verification (OOP weight=12, total unique topics across Common Foundation + Java Backend)
        MvcResult readinessRes = mockMvc.perform(get("/api/v1/progress/readiness")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedUniqueTopicsCount").value(1))
                .andExpect(jsonPath("$.uniqueTopicsCount").value(10)) // 6 CF + 4 unique Java Backend (OOP, SQL shared!)
                .andExpect(jsonPath("$.completedUniqueWeight").value(15.0))
                .andReturn();
        JsonNode readinessJson = objectMapper.readTree(readinessRes.getResponse().getContentAsString());
        assertThat(readinessJson.get("disclaimer").asText())
                .isEqualTo("Represents learning progress, not actual placement probability");

        // Multi-prerequisite unlocking check: Spring Boot requires BOTH Java Core AND SQL
        mockMvc.perform(patch("/api/v1/progress/topics/" + TOPIC_JAVA_CORE_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk());

        // Still locked because SQL is not complete yet
        mockMvc.perform(get("/api/v1/roadmap/topics/" + TOPIC_SPRING_BOOT_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibilityStatus").value("LOCKED"))
                .andExpect(jsonPath("$.blockingPrerequisites[0].topicId").value(TOPIC_SQL_ID));

        mockMvc.perform(patch("/api/v1/progress/topics/" + TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk());

        // Now Spring Boot is UNLOCKED!
        mockMvc.perform(get("/api/v1/roadmap/topics/" + TOPIC_SPRING_BOOT_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibilityStatus").value("UNLOCKED"));
    }

    @Test
    void adminSyllabusManagementCycleDetectionValidationAndRbacShouldWork() throws Exception {
        String studentToken = registerStudent("Student Guard", "student.admincheck@example.com");
        String adminToken = createAndLoginAdmin("admin.syllabus@example.com");

        // 1. Student blocked from all Admin syllabus APIs
        mockMvc.perform(get("/api/v1/admin/domains")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/topics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slug", "unauthorized-topic",
                                "title", "Unauthorized Topic",
                                "weight", 5.0,
                                "estimatedHours", 2.0,
                                "difficulty", "BEGINNER"
                        ))))
                .andExpect(status().isForbidden());

        // 2. Circular prerequisite dependency rejection (OOP -> DSA already exists; adding DSA -> OOP or OOP -> Spring Boot cycle)
        // Currently: DSA requires OOP. Adding OOP requires DSA creates a 2-node cycle!
        mockMvc.perform(post("/api/v1/admin/prerequisites")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "topicId", TOPIC_OOP_ID,
                                "prerequisiteTopicId", TOPIC_DSA_ID
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PREREQUISITE_CYCLE"));

        // 3-node cycle check: Spring Boot -> Java Core -> OOP. Adding OOP requires Spring Boot must be rejected!
        mockMvc.perform(post("/api/v1/admin/prerequisites")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "topicId", TOPIC_OOP_ID,
                                "prerequisiteTopicId", TOPIC_SPRING_BOOT_ID
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PREREQUISITE_CYCLE"));

        // 3. Create Draft Syllabus Version cloned from v1.0.0, add topic WITHOUT subtopics, verify validation blocks publish
        MvcResult draftRes = mockMvc.perform(post("/api/v1/admin/syllabus-versions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "versionCode", "v2.0.0-draft",
                                "title", "Curriculum 2026 v2",
                                "description", "Draft with system design",
                                "cloneFromVersionId", PUBLISHED_VERSION_V1
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        String draftVersionId = objectMapper.readTree(draftRes.getResponse().getContentAsString()).get("id").asText();

        // Create a canonical topic mapped to Java Backend in the draft version
        MvcResult topicRes = mockMvc.perform(post("/api/v1/admin/topics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slug", "distributed-caching-redis",
                                "title", "Distributed Caching with Redis",
                                "description", "Cache-aside, TTL, rate limiting, and pub/sub",
                                "weight", 10.0,
                                "estimatedHours", 8.0,
                                "difficulty", "INTERMEDIATE",
                                "domainAssignments", List.of(Map.of(
                                        "domainId", JAVA_BACKEND_ID,
                                        "syllabusVersionId", draftVersionId,
                                        "displayOrder", 7,
                                        "core", false
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String newTopicId = objectMapper.readTree(topicRes.getResponse().getContentAsString()).get("id").asText();

        // Validation must report SUBTOPICS_REQUIRED
        mockMvc.perform(get("/api/v1/admin/syllabus-versions/" + draftVersionId + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.issues[0].code").value("SUBTOPICS_REQUIRED"));

        // Publish must fail before adding a subtopic
        mockMvc.perform(post("/api/v1/admin/syllabus-versions/" + draftVersionId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("SYLLABUS_VALIDATION_FAILED"));

        // Add subtopic to the new topic -> validation passes
        mockMvc.perform(post("/api/v1/admin/topics/" + newTopicId + "/subtopics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Cache-Aside & Eviction Policies",
                                "description", "LRU, LFU, TTL, and stampede prevention",
                                "displayOrder", 1,
                                "estimatedMinutes", 45
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/syllabus-versions/" + draftVersionId + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        // Publish v2, then deactivate v2 and re-verify audit logs exist!
        mockMvc.perform(post("/api/v1/admin/syllabus-versions/" + draftVersionId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));

        // Re-create v1 as active published version by creating a clone from v1 and publishing so shared DB state stays clean if any test runs after
        MvcResult restoreDraft = mockMvc.perform(post("/api/v1/admin/syllabus-versions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "versionCode", "v1.0.1-" + UUID.randomUUID().toString().substring(0, 6),
                                "title", "Restored Curriculum",
                                "cloneFromVersionId", PUBLISHED_VERSION_V1
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String restoredId = objectMapper.readTree(restoreDraft.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/admin/syllabus-versions/" + restoredId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Regression: Draft containing DSA without its prerequisite OOP must report MISSING_PREREQUISITE_IN_VERSION
        MvcResult incompleteDraftRes = mockMvc.perform(post("/api/v1/admin/syllabus-versions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "versionCode", "v-missing-prereq-" + UUID.randomUUID().toString().substring(0, 6),
                                "title", "Incomplete Draft"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String incompleteDraftId = objectMapper.readTree(incompleteDraftRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/v1/admin/domains/" + COMMON_FOUNDATION_ID + "/topics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "syllabusVersionId", incompleteDraftId,
                                "items", List.of(Map.of(
                                        "topicId", TOPIC_DSA_ID,
                                        "displayOrder", 1,
                                        "core", true
                                ))
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/syllabus-versions/" + incompleteDraftId + "/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.issues[0].code").value("MISSING_PREREQUISITE_IN_VERSION"));

        // Deactivate the test draft cleanly
        mockMvc.perform(post("/api/v1/admin/syllabus-versions/" + incompleteDraftId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }
}
