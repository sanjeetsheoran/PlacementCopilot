package com.placementcopilot.phase8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.core.GeminiGenerateResult;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.rag.repository.RagVectorJdbcRepository;
import com.placementcopilot.ai.rag.service.RagIngestionService;
import com.placementcopilot.ai.rag.service.RagRetrievalService;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhaseV12ProductAiDepthTest {

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void registerStorageRoot(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root", () -> tempStorageDir.toAbsolutePath().toString());
    }

    private static final UUID DOMAIN_COMMON_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID TOPIC_SQL_ID = UUID.fromString("30000000-0000-0000-0000-000000000004");
    private static final UUID TOPIC_SPRING_SEC_ID = UUID.fromString("30000000-0000-0000-0000-000000000009");
    private static final UUID TOPIC_DOCKER_ID = UUID.fromString("30000000-0000-0000-0000-000000000011");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RagIngestionService ragIngestionService;
    @Autowired private RagRetrievalService ragRetrievalService;

    @MockitoBean private GeminiGatewayClient geminiGatewayClient;

    private static float[] basisVector(int axis) {
        float[] vec = new float[768];
        vec[axis] = 1.0f;
        return vec;
    }

    private static byte[] createSimplePdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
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

    @Test
    void hybridReciprocalRankFusionShouldBoostChunksMatchedByBothSemanticAndKeywordLegs() {
        UUID docId = UUID.randomUUID();
        UUID chunkSemOnly = UUID.randomUUID();
        UUID chunkBoth = UUID.randomUUID();
        UUID chunkKwOnly = UUID.randomUUID();

        var r1 = new RagVectorJdbcRepository.RetrievedChunkRow(chunkSemOnly, docId, "Doc A", 0, "Semantic top hit", 0.92);
        var r2 = new RagVectorJdbcRepository.RetrievedChunkRow(chunkBoth, docId, "Doc B", 1, "B-Tree + pgvector hybrid hit", 0.85);
        var k1 = new RagVectorJdbcRepository.RetrievedChunkRow(chunkKwOnly, docId, "Doc C", 2, "Keyword top hit", 0.90);
        var k2 = new RagVectorJdbcRepository.RetrievedChunkRow(chunkBoth, docId, "Doc B", 1, "B-Tree + pgvector hybrid hit", 0.70);

        List<RagVectorJdbcRepository.RetrievedChunkRow> fused = RagRetrievalService.mergeWithReciprocalRankFusion(
                List.of(r1, r2),
                List.of(k1, k2),
                3
        );

        assertThat(fused).hasSize(3);
        // chunkBoth ranks #2 in both semantic (1/62) and keyword (1/62) => sum 2/62 > 1/61
        assertThat(fused.get(0).chunkId()).isEqualTo(chunkBoth);
        assertThat(fused.get(0).similarity()).isEqualTo(0.85);
    }

    @Test
    void savedBlueprintsNotesIdorResumeTopicMatchingAndMultiTurnInterviewShouldWork() throws Exception {
        when(geminiGatewayClient.generateEmbedding(any(AiConfig.class), any(), anyInt()))
                .thenReturn(basisVector(0));

        when(geminiGatewayClient.generateStructuredJson(any(AiConfig.class), any(), any(), any()))
                .thenAnswer(inv -> {
                    AiConfig cfg = inv.getArgument(0);
                    return switch (cfg.getFeatureKey()) {
                        case "TOPIC_BLUEPRINT" -> new GeminiGenerateResult("""
                                {
                                  "overviewAndWhyItMatters": "SQL indexing and MVCC isolation frequently decide senior backend screening rounds.",
                                  "stepByStepPlan": [
                                    {
                                      "phaseLabel": "Phase 1: Indexing & Query Plans",
                                      "focusSubtopics": ["Composite Indexes, Covering Scans & EXPLAIN ANALYZE"],
                                      "actionableTasks": ["Inspect seq scans vs index-only scans"],
                                      "estimatedDuration": "3 days"
                                    }
                                  ],
                                  "mustKnowConcepts": ["Leftmost prefix index order", "PostgreSQL MVCC snapshots"],
                                  "practiceAndMiniProject": "Optimize 5 slow reporting queries with composite indexes.",
                                  "topInterviewQuestions": [
                                    {
                                      "question": "When does PostgreSQL prefer a sequential scan over a B-Tree index?",
                                      "answerHint": "When selectivity is low and random heap page fetches exceed sequential reads."
                                    }
                                  ],
                                  "citedSourceIds": ["SRC-1"]
                                }
                                """, cfg.getModelName(), 180, 140, 320);
                        case "RESUME_ANALYZER" -> new GeminiGenerateResult("""
                                {
                                  "atsScore": 82,
                                  "overallScore": 84,
                                  "strengths": ["Solid Core Java foundations"],
                                  "weaknesses": ["Deepen SQL Indexing metrics"],
                                  "missingSections": [],
                                  "bulletImprovements": [
                                    {
                                      "original": "Worked on backend APIs",
                                      "improved": "Optimized PostgreSQL B-Tree queries cutting p95 latency by 45%",
                                      "reason": "Quantified performance outcome"
                                    }
                                  ],
                                  "recommendedKeywords": ["Spring Security", "Docker Containers"],
                                  "sectionFeedback": [
                                    { "section": "Experience", "score": 84, "feedback": "Add architecture numbers" }
                                  ]
                                }
                                """, cfg.getModelName(), 150, 120, 270);
                        case "JD_MATCHER" -> new GeminiGenerateResult("""
                                {
                                  "matchPercentage": 74,
                                  "overallScore": 77,
                                  "matchedSkills": ["Java", "REST APIs"],
                                  "missingSkills": ["SQL Indexing", "Spring Security"],
                                  "tailoredBullets": [
                                    { "targetSection": "Projects", "suggestion": "Highlight JWT filter chain enforcement" }
                                  ],
                                  "recommendedTopicSlugs": ["sql-relational-databases"],
                                  "actionPlan": ["Practice EXPLAIN ANALYZE and Spring Security filter chains"]
                                }
                                """, cfg.getModelName(), 160, 130, 290);
                        case "MOCK_INTERVIEW" -> new GeminiGenerateResult("""
                                {
                                  "question": "Given your explanation of indexes, how would a composite index behave on equality + range filters?",
                                  "expectedFocusAreas": ["Leftmost prefix", "Equality before range column"],
                                  "hintsAvailable": ["Think B-Tree sort order"]
                                }
                                """, cfg.getModelName(), 90, 50, 140);
                        case "ANSWER_EVALUATION" -> new GeminiGenerateResult("""
                                {
                                  "overallScore": 88,
                                  "rubricScores": { "accuracy": 23, "completeness": 22, "clarity": 21, "depth": 22 },
                                  "strengths": ["Clear index scan reasoning"],
                                  "gaps": ["Discuss write amplification on over-indexed tables"],
                                  "idealAnswerOutline": "Place equality columns before range columns in B-Tree key tuple.",
                                  "followUpQuestion": "What happens to write throughput with 8 indexes on one table?"
                                }
                                """, cfg.getModelName(), 100, 70, 170);
                        default -> throw new IllegalStateException("Unexpected feature: " + cfg.getFeatureKey());
                    };
                });

        // Index a curated chunk so hybrid retrieval returns SRC-1 cleanly
        ragIngestionService.ingestSystemDocument(
                "V12 Hybrid SQL Reference",
                "MARKDOWN",
                "PostgreSQL composite B-Tree index scans follow the leftmost prefix rule cleanly.",
                DOMAIN_COMMON_ID,
                TOPIC_SQL_ID
        );

        // Hybrid retrieval integration sanity on H2 (embedding + keyword overlap)
        RagRetrievalService.RagRetrievalContext ragCtx = ragRetrievalService.retrieveForQuery(
                null,
                "composite B-Tree leftmost prefix",
                DOMAIN_COMMON_ID,
                TOPIC_SQL_ID
        );
        assertThat(ragCtx.hasSources()).isTrue();
        assertThat(ragCtx.sourcesById()).containsKey("SRC-1");

        String studentAToken = registerStudent("Alice V12", "alice.v12@example.com");
        String studentBToken = registerStudent("Bob V12", "bob.v12@example.com");

        // 1. Saved Topic Blueprint lifecycle + IDOR Isolation
        mockMvc.perform(get("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("domainId", DOMAIN_COMMON_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overviewAndWhyItMatters").exists())
                .andExpect(jsonPath("$.verifiedCitations[0].sourceId").value("SRC-1"));

        mockMvc.perform(put("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint/notes", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("notes", "Remember index-only scans!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userNotes").value("Remember index-only scans!"));

        // Regenerate keeps saved userNotes & updated blueprint persisted
        mockMvc.perform(post("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userNotes").value("Remember index-only scans!"));

        mockMvc.perform(get("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userNotes").value("Remember index-only scans!"))
                .andExpect(jsonPath("$.stepByStepPlan.length()").value(1));

        // IDOR check: Student B has no access to Student A's saved blueprint or notes
        mockMvc.perform(get("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_SQL_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNoContent());

        // 2. Resume Analysis History & Skill-Gap to Roadmap Topic Matching
        byte[] pdfBytes = createSimplePdf("Alice Java Spring Boot PostgreSQL");
        MockMultipartFile pdfFile = new MockMultipartFile("file", "alice_cv.pdf", "application/pdf", pdfBytes);
        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/resumes")
                        .file(pdfFile)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isCreated())
                .andReturn();
        String resumeId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/resumes/{resumeId}/analyze", resumeId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetRole", "Backend Engineer"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gapTopicMatches.length()").isNotEmpty())
                .andExpect(jsonPath("$.recommendedTopics.length()").isNotEmpty());

        MvcResult jdRes = mockMvc.perform(post("/api/v1/resumes/{resumeId}/match-jd", resumeId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetRole", "Java Backend",
                                "companyName", "ScaleCorp",
                                "jobDescriptionText", "Looking for strong Java backend engineer with PostgreSQL indexing and Spring Security JWT experience."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gapTopicMatches[0].topicId").exists())
                .andReturn();
        JsonNode jdNode = objectMapper.readTree(jdRes.getResponse().getContentAsString());
        List<String> matchedTopicIds = jdNode.get("gapTopicMatches").findValuesAsText("topicId");
        assertThat(matchedTopicIds).contains(TOPIC_SQL_ID.toString(), TOPIC_SPRING_SEC_ID.toString());

        // Analysis history endpoint scoped strictly to authenticated user
        mockMvc.perform(get("/api/v1/resumes/analyses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/resumes/analyses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 3. Multi-Turn Mock Interview previousTurns + Final Readiness Scorecard
        MvcResult interviewStart = mockMvc.perform(post("/api/v1/ai/mock-interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "domainId", DOMAIN_COMMON_ID,
                                "topicId", TOPIC_SQL_ID,
                                "difficulty", "INTERMEDIATE",
                                "targetRole", "Backend Engineer",
                                "questionCount", 3
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String interviewSessionId = objectMapper.readTree(interviewStart.getResponse().getContentAsString())
                .path("session").path("id").asText();

        for (int turn = 1; turn <= 3; turn++) {
            Map<String, Object> body = turn == 1
                    ? Map.of("userAnswer", "Indexes speed up lookups using balanced B-Tree leaf pointers.")
                    : Map.of(
                            "userAnswer", "Composite indexes match equality predicates left-to-right before range columns.",
                            "previousTurns", List.of(Map.of(
                                    "question", "Earlier Q" + (turn - 1),
                                    "answer", "Earlier answer discussing B-Tree scans"
                            ))
                    );

            MvcResult turnRes = mockMvc.perform(post("/api/v1/ai/mock-interviews/{id}/answer", interviewSessionId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isOk())
                    .andReturn();

            if (turn == 3) {
                JsonNode turnJson = objectMapper.readTree(turnRes.getResponse().getContentAsString());
                assertThat(turnJson.get("sessionCompleted").asBoolean()).isTrue();
                JsonNode report = turnJson.get("summaryReport");
                assertThat(report.get("technicalDepthScore").asInt()).isEqualTo(88);
                assertThat(report.get("clarityScore").asInt()).isEqualTo(84);
                assertThat(report.get("edgeCaseHandlingScore").asInt()).isEqualTo(90);
                assertThat(report.get("actionableImprovements").get(0).asText())
                        .contains("write amplification");
            }
        }

        verify(geminiGatewayClient, atLeastOnce()).generateStructuredJson(
                argThat(c -> "ANSWER_EVALUATION".equals(c.getFeatureKey())),
                any(),
                argThat(prompt -> prompt.contains("<previous_turns>") && prompt.contains("Earlier Q1")),
                any()
        );

        verify(geminiGatewayClient, atLeastOnce()).generateStructuredJson(
                argThat(c -> "TOPIC_BLUEPRINT".equals(c.getFeatureKey())),
                any(),
                argThat(prompt -> prompt.contains("<student_context>")
                        && prompt.contains("Remaining / Incomplete Priority")),
                any()
        );

        verify(geminiGatewayClient, atLeastOnce()).generateStructuredJson(
                argThat(c -> "MOCK_INTERVIEW".equals(c.getFeatureKey())),
                any(),
                argThat(prompt -> prompt.contains("<student_context>")
                        && prompt.contains("Latest Resume Snapshot")
                        && prompt.contains("alice_cv.pdf")),
                any()
        );
    }
}
