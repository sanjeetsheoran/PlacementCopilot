package com.placementcopilot.phase6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.core.GeminiGenerateResult;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.entity.UserRole;
import com.placementcopilot.auth.repository.RoleRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase6RagIntegrationTest {

    private static final String DOMAIN_COMMON_ID = "20000000-0000-0000-0000-000000000001";
    private static final String TOPIC_OOP_ID = "30000000-0000-0000-0000-000000000001";
    private static final String TOPIC_SQL_ID = "30000000-0000-0000-0000-000000000004";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private GeminiGatewayClient geminiGatewayClient;

    private static float[] basisVector(int primaryAxis, float secondaryWeight) {
        float[] v = new float[768];
        v[primaryAxis] = 1.0f;
        if (secondaryWeight != 0.0f) {
            v[(primaryAxis + 1) % 768] = secondaryWeight;
        }
        return v;
    }

    private String registerStudent(String name, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String createAndLoginAdmin(String email) throws Exception {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            User admin = new User();
            admin.setEmail(email);
            admin.setFullName("RAG Knowledge Admin");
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
    void ragIngestionDedupPgvectorRetrievalAndCitationFilteringShouldWork() throws Exception {
        // Deterministic 768-d vectors matching semantic topics cleanly
        when(geminiGatewayClient.generateEmbedding(any(AiConfig.class), any(), anyInt()))
                .thenAnswer(inv -> {
                    String argText = inv.getArgument(1, String.class);
                    String text = argText != null ? argText.toLowerCase() : "";
                    if (text.contains("b-tree") || text.contains("sql") || text.contains("index")) {
                        return basisVector(0, 0.05f);
                    }
                    return basisVector(1, 0.05f);
                });

        when(geminiGatewayClient.generateStructuredJson(any(AiConfig.class), any(), any(), any()))
                .thenAnswer(inv -> {
                    AiConfig cfg = inv.getArgument(0);
                    return switch (cfg.getFeatureKey()) {
                        case "STUDY_ASSISTANT" -> new GeminiGenerateResult("""
                                {
                                  "answer": "PostgreSQL B-Tree indexes keep keys balanced for fast O(log N) lookups.",
                                  "keyConcepts": ["B-Tree", "Balanced Search", "Range Scans"],
                                  "followUpSuggestions": ["How do composite index columns order matter?"],
                                  "practicePrompt": "Write a CREATE INDEX statement for (user_id, created_at DESC)",
                                  "citedSourceIds": ["SRC-1", "SRC-99-HALLUCINATED"]
                                }
                                """, cfg.getModelName(), 120, 80, 200);
                        case "QUESTION_GENERATOR" -> new GeminiGenerateResult("""
                                {
                                  "questions": [
                                    {
                                      "type": "MCQ",
                                      "prompt": "What data structure underlies standard PostgreSQL indexes?",
                                      "options": ["B-Tree", "Linked List", "Trie", "Bloom Filter"],
                                      "correctAnswer": "B-Tree",
                                      "explanation": "Balanced B-Tree pages enable logarithmic equality and range queries.",
                                      "hints": ["Balanced tree structure"]
                                    }
                                  ],
                                  "citedSourceIds": ["SRC-1", "SRC-FAKE"]
                                }
                                """, cfg.getModelName(), 110, 90, 200);
                        default -> throw new IllegalStateException("Unexpected feature: " + cfg.getFeatureKey());
                    };
                });

        // 1. Unauthenticated & Student RBAC checks on /api/v1/admin/rag/**
        mockMvc.perform(get("/api/v1/admin/rag/documents"))
                .andExpect(status().isUnauthorized());

        String studentToken = registerStudent("RAG Student", "rag.student@example.com");
        mockMvc.perform(get("/api/v1/admin/rag/documents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/rag/documents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Blocked",
                                "sourceType", "MARKDOWN",
                                "content", "Unauthorized student upload attempt content block"
                        ))))
                .andExpect(status().isForbidden());

        String adminToken = createAndLoginAdmin("rag.admin@example.com");

        // 2. Admin ingests SQL B-Tree Markdown document & OOP Markdown file
        String sqlNotes = "SQL B-Tree Indexing Deep Dive: A balanced B-Tree keeps sorted tuples across leaf pages so equality and range predicates execute in logarithmic time.";
        MvcResult sqlDocRes = mockMvc.perform(post("/api/v1/admin/rag/documents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "PostgreSQL B-Tree Indexing Guide",
                                "sourceType", "SYLLABUS",
                                "content", sqlNotes,
                                "domainId", DOMAIN_COMMON_ID,
                                "topicId", TOPIC_SQL_ID
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.chunkCount").value(1))
                .andExpect(jsonPath("$.status").value("INDEXED"))
                .andExpect(jsonPath("$.duplicateSkipped").value(false))
                .andReturn();
        String sqlDocId = objectMapper.readTree(sqlDocRes.getResponse().getContentAsString()).get("id").asText();

        MockMultipartFile oopMdFile = new MockMultipartFile(
                "file",
                "oop_polymorphism.md",
                "text/markdown",
                "# OOP Polymorphism\nMethod overriding resolves dynamically at runtime using virtual method dispatch.".getBytes(StandardCharsets.UTF_8)
        );
        MvcResult oopDocRes = mockMvc.perform(multipart("/api/v1/admin/rag/documents/upload")
                        .file(oopMdFile)
                        .param("title", "OOP Polymorphism Notes")
                        .param("domainId", DOMAIN_COMMON_ID)
                        .param("topicId", TOPIC_OOP_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceType").value("MARKDOWN"))
                .andReturn();
        String oopDocId = objectMapper.readTree(oopDocRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Duplicate checksum upload skips re-embedding idempotently (200 duplicateSkipped=true)
        mockMvc.perform(post("/api/v1/admin/rag/documents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Duplicate SQL Guide",
                                "sourceType", "SYLLABUS",
                                "content", sqlNotes,
                                "domainId", DOMAIN_COMMON_ID,
                                "topicId", TOPIC_SQL_ID
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sqlDocId))
                .andExpect(jsonPath("$.duplicateSkipped").value(true));

        // Exactly 2 chunk embedding calls happened during ingestion (not 3)
        verify(geminiGatewayClient, times(2)).generateEmbedding(any(AiConfig.class), any(), anyInt());

        // 4. Study Assistant retrieves real SQL chunk and strips hallucinated SRC-99-HALLUCINATED citation
        MvcResult studySessRes = mockMvc.perform(post("/api/v1/ai/study-assistant/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "domainId", DOMAIN_COMMON_ID,
                                "topicId", TOPIC_SQL_ID,
                                "title", "SQL Indexes RAG Check"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String studySessionId = objectMapper.readTree(studySessRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/ai/study-assistant/sessions/" + studySessionId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "message", "How do SQL B-tree indexes work?",
                                "includeRagContext", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citedSourceIds.length()").value(1))
                .andExpect(jsonPath("$.citedSourceIds[0]").value("SRC-1"))
                .andExpect(jsonPath("$.verifiedCitations.length()").value(1))
                .andExpect(jsonPath("$.verifiedCitations[0].documentTitle").value("PostgreSQL B-Tree Indexing Guide"));

        // Verify <rag_sources> passed into Study Assistant prompt contained ONLY SQL chunk (filtered by topic + cosine sim)
        verify(geminiGatewayClient, atLeastOnce()).generateStructuredJson(
                argThat(c -> "STUDY_ASSISTANT".equals(c.getFeatureKey())),
                any(),
                argThat(p -> p.contains("<rag_sources>")
                        && p.contains("PostgreSQL B-Tree Indexing Guide")
                        && !p.contains("OOP Polymorphism Notes")),
                any()
        );

        // Persisted message detail retains verified citation metadata
        mockMvc.perform(get("/api/v1/ai/sessions/" + studySessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[1].verifiedCitations.length()").value(1))
                .andExpect(jsonPath("$.messages[1].citations[0]").value("SRC-1"));

        // 5. Practice Question Generator grounds on SQL RAG sources and strips hallucinated SRC-FAKE
        mockMvc.perform(post("/api/v1/ai/questions/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "domainId", DOMAIN_COMMON_ID,
                                "topicId", TOPIC_SQL_ID,
                                "questionType", "MCQ",
                                "difficulty", "INTERMEDIATE",
                                "count", 1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedCitations.length()").value(1))
                .andExpect(jsonPath("$.verifiedCitations[0].sourceId").value("SRC-1"));

        // 6. Admin delete cascades & audit log records INGEST_RAG_DOCUMENT + DELETE_RAG_DOCUMENT
        mockMvc.perform(delete("/api/v1/admin/rag/documents/" + sqlDocId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/admin/rag/documents/" + oopDocId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        MvcResult docsAfterDelete = mockMvc.perform(get("/api/v1/admin/rag/documents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(docsAfterDelete.getResponse().getContentAsString()).size()).isZero();

        MvcResult auditRes = mockMvc.perform(get("/api/v1/admin/audit-logs?action=INGEST_RAG_DOCUMENT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode auditJson = objectMapper.readTree(auditRes.getResponse().getContentAsString());
        assertThat(auditJson.get("totalElements").asInt()).isGreaterThanOrEqualTo(2);
    }
}
