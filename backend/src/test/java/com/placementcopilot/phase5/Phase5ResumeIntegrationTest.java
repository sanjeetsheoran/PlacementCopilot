package com.placementcopilot.phase5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.core.GeminiGenerateResult;
import com.placementcopilot.ai.entity.AiConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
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
class Phase5ResumeIntegrationTest {

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void registerStorageRoot(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root", () -> tempStorageDir.toAbsolutePath().toString());
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private GeminiGatewayClient geminiGatewayClient;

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

    @Test
    void resumeUploadValidationAtsJdMatchAndIdorIsolationShouldWork() throws Exception {
        // 1. Unauthenticated blocked with 401
        mockMvc.perform(get("/api/v1/resumes"))
                .andExpect(status().isUnauthorized());

        String studentAToken = registerStudent("Resume Alpha", "resume.alpha@example.com");
        String studentBToken = registerStudent("Resume Beta", "resume.beta@example.com");

        // 2. Reject spoofed non-PDF bytes
        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", "Not really PDF bytes".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/resumes")
                        .file(spoofed)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_FILE_TYPE"));

        // 3. Upload valid PDF -> auto-marked primary=true
        byte[] pdfBytes = ResumeFileValidationAndStorageUnitTest.createPdfBytes(
                "Meera Nair Backend Engineer Java OOP Arrays SQL"
        );
        MockMultipartFile pdfUpload = new MockMultipartFile(
                "file", "meera_resume.pdf", "application/pdf", pdfBytes
        );
        MvcResult pdfRes = mockMvc.perform(multipart("/api/v1/resumes")
                        .file(pdfUpload)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.primary").value(true))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andReturn();
        String pdfId = objectMapper.readTree(pdfRes.getResponse().getContentAsString()).get("id").asText();

        // 4. Upload valid DOCX -> primary=false, then promote to primary
        byte[] docxBytes = ResumeFileValidationAndStorageUnitTest.createDocxBytes(
                "Cloud DevOps Projects Docker Linux Pipelines"
        );
        MockMultipartFile docxUpload = new MockMultipartFile(
                "file", "meera_cloud.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes
        );
        MvcResult docxRes = mockMvc.perform(multipart("/api/v1/resumes")
                        .file(docxUpload)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.primary").value(false))
                .andReturn();
        String docxId = objectMapper.readTree(docxRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/api/v1/resumes/" + docxId + "/primary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primary").value(true));

        // 5. Safe download returns nosniff + attachment + original bytes
        MvcResult downloadRes = mockMvc.perform(get("/api/v1/resumes/" + pdfId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn();
        assertThat(downloadRes.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment");
        assertThat(downloadRes.getResponse().getContentAsByteArray()).isEqualTo(pdfBytes);

        // 6. Mock Gemini ATS & JD Matcher
        when(geminiGatewayClient.generateStructuredJson(any(AiConfig.class), any(), any(), any()))
                .thenAnswer(inv -> {
                    AiConfig cfg = inv.getArgument(0);
                    return switch (cfg.getFeatureKey()) {
                        case "RESUME_ANALYZER" -> new GeminiGenerateResult("""
                                {
                                  "atsScore": 82,
                                  "overallScore": 84,
                                  "strengths": ["Clear Java backend stack", "Strong database exposure"],
                                  "weaknesses": ["Add quantifiable latency or throughput metrics"],
                                  "missingSections": [],
                                  "bulletImprovements": [
                                    {
                                      "original": "Built backend APIs in Java",
                                      "improved": "Engineered Spring Boot REST APIs serving 10k req/day with 40ms p95 latency",
                                      "reason": "Adds scale and measurable impact"
                                    }
                                  ],
                                  "recommendedKeywords": ["Spring Boot", "PostgreSQL", "Docker"],
                                  "sectionFeedback": [
                                    { "section": "Technical Skills", "score": 88, "feedback": "Well-structured core backend stack" }
                                  ]
                                }
                                """, cfg.getModelName(), 200, 120, 320);
                        case "JD_MATCHER" -> new GeminiGenerateResult("""
                                {
                                  "matchPercentage": 74,
                                  "overallScore": 76,
                                  "matchedSkills": ["Java", "OOP", "SQL"],
                                  "missingSkills": ["Spring Boot REST APIs", "Query Indexing"],
                                  "tailoredBullets": [
                                    {
                                      "targetSection": "Projects",
                                      "suggestion": "Highlight REST endpoint pagination and PostgreSQL index optimization"
                                    }
                                  ],
                                  "recommendedTopicSlugs": ["sql-relational-databases", "nonexistent-hallucinated-slug"],
                                  "actionPlan": ["Review SQL indexing and B-trees", "Build a secured Spring Boot REST CRUD service"]
                                }
                                """, cfg.getModelName(), 240, 130, 370);
                        default -> throw new IllegalStateException("Unexpected feature: " + cfg.getFeatureKey());
                    };
                });

        mockMvc.perform(post("/api/v1/resumes/" + pdfId + "/analyze")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetRole", "Java Backend Engineer"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.atsScore").value(82))
                .andExpect(jsonPath("$.bulletImprovements.length()").value(1));

        MvcResult matchRes = mockMvc.perform(post("/api/v1/resumes/" + pdfId + "/match-jd")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetRole", "Java Backend Developer",
                                "companyName", "Acme Systems",
                                "jobDescriptionText", "We are hiring a Java Backend Developer skilled in Java, OOP, Spring Boot REST APIs, PostgreSQL query tuning, and microservices architecture."
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matchPercentage").value(74))
                .andExpect(jsonPath("$.recommendedTopics.length()").value(1))
                .andExpect(jsonPath("$.recommendedTopics[0].slug").value("sql-relational-databases"))
                .andReturn();
        JsonNode matchJson = objectMapper.readTree(matchRes.getResponse().getContentAsString());
        assertThat(matchJson.get("recommendedTopics").get(0).get("topicId").asText()).isNotBlank();

        // Detail endpoint includes saved ATS + JD match results
        mockMvc.perform(get("/api/v1/resumes/" + pdfId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractedTextPreview").value(org.hamcrest.Matchers.containsString("Meera Nair")))
                .andExpect(jsonPath("$.atsAnalyses.length()").value(1))
                .andExpect(jsonPath("$.jdMatches.length()").value(1));

        // 7. Cross-user IDOR isolation -> 404 everywhere for Student B
        mockMvc.perform(get("/api/v1/resumes/" + pdfId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/resumes/" + pdfId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/resumes/" + pdfId + "/primary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/resumes/" + pdfId + "/analyze")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/resumes/" + pdfId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // 8. Delete primary DOCX -> auto-promotes PDF resume back to primary
        mockMvc.perform(delete("/api/v1/resumes/" + docxId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/resumes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(pdfId))
                .andExpect(jsonPath("$[0].primary").value(true));

        // Cleanup remaining PDF
        mockMvc.perform(delete("/api/v1/resumes/" + pdfId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());
    }
}
