package com.placementcopilot.phase8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.config.AiProperties;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.core.GeminiGenerateResult;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.rag.service.CuratedRagKnowledgeSeeder;
import com.placementcopilot.ai.rag.service.RagIngestionService;
import com.placementcopilot.ai.repository.AiConfigRepository;
import com.placementcopilot.ai.repository.AiUsageLogRepository;
import com.placementcopilot.domain.entity.LearningResource;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhaseV11CurriculumAndBlueprintTest {

    private static final UUID DOMAIN_COMMON_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID TOPIC_OOP_ID = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final UUID TOPIC_DSA_ID = UUID.fromString("30000000-0000-0000-0000-000000000002");
    private static final UUID TOPIC_MLOPS_ID = UUID.fromString("30000000-0000-0000-0000-000000000027");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DomainCatalogService domainCatalogService;
    @Autowired private AiConfigRepository aiConfigRepository;
    @Autowired private AiUsageLogRepository aiUsageLogRepository;
    @Autowired private RagIngestionService ragIngestionService;

    @MockitoBean private GeminiGatewayClient geminiGatewayClient;

    private static float[] normalizedVector(int axis) {
        float[] vec = new float[768];
        vec[axis] = 1.0f;
        return vec;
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
    void v11ShouldExpandCurriculumDepthAndSeedResourcesAcrossAll27Topics() {
        assertThat(aiConfigRepository.findByFeatureKey("TOPIC_BLUEPRINT")).isPresent();

        // Preserve Topic 1 OOP exact 4 subtopics for Phase 2 compatibility
        List<Subtopic> oopSubtopics = domainCatalogService.getActiveSubtopicsForTopic(TOPIC_OOP_ID);
        assertThat(oopSubtopics).hasSize(4);

        // Verify Topics 2..27 each have 7+ sequential subtopics and >= 2 curated resources
        for (int idx = 2; idx <= 27; idx++) {
            UUID topicId = UUID.fromString(String.format("30000000-0000-0000-0000-%012d", idx));
            List<Subtopic> subtopics = domainCatalogService.getActiveSubtopicsForTopic(topicId);
            assertThat(subtopics)
                    .as("Topic %02d should have >= 7 active subtopics", idx)
                    .hasSizeGreaterThanOrEqualTo(7);

            List<LearningResource> resources = domainCatalogService
                    .getActiveResourcesByTopicIds(List.of(topicId))
                    .getOrDefault(topicId, List.of());
            assertThat(resources)
                    .as("Topic %02d should have >= 2 active learning resources", idx)
                    .hasSizeGreaterThanOrEqualTo(2);
        }

        // Verify newly added MLOps topic #27 & DSA #2 details
        assertThat(domainCatalogService.getActiveSubtopicsForTopic(TOPIC_DSA_ID)).hasSize(9);
        assertThat(domainCatalogService.getActiveSubtopicsForTopic(TOPIC_MLOPS_ID)).hasSize(7);
    }

    @Test
    void studyBlueprintShouldEnforceAuthUseRagAndFilterHallucinatedCitations() throws Exception {
        // 1. Auth required
        mockMvc.perform(post("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_DSA_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        // 2. Mock embeddings and Gemini structured output
        when(geminiGatewayClient.generateEmbedding(any(AiConfig.class), any(), anyInt()))
                .thenReturn(normalizedVector(0));

        when(geminiGatewayClient.generateStructuredJson(any(AiConfig.class), any(), any(), any()))
                .thenAnswer(inv -> {
                    AiConfig cfg = inv.getArgument(0);
                    return new GeminiGenerateResult("""
                            {
                              "overviewAndWhyItMatters": "DSA fundamentals govern 70% of coding screens across backend and ML interviews.",
                              "stepByStepPlan": [
                                {
                                  "phaseLabel": "Phase 1: Core Linear & Hashing Patterns",
                                  "focusSubtopics": ["Arrays, Strings & Sliding Window", "Hashing, Frequency Maps & Prefix Sums"],
                                  "actionableTasks": ["Solve 10 sliding window problems", "Verify O(n) space/time trade-offs"],
                                  "estimatedDuration": "4 days"
                                }
                              ],
                              "mustKnowConcepts": ["Sliding window invariant", "Monotonic binary search predicate"],
                              "practiceAndMiniProject": "Build a clean template sheet of 15 canonical sliding window and graph problems.",
                              "topInterviewQuestions": [
                                {
                                  "question": "When do you choose Kahn's BFS over DFS for topological sort?",
                                  "answerHint": "Kahn's exposes cycle detection directly via processed node count vs V."
                                }
                              ],
                              "citedSourceIds": ["SRC-1", "SRC-404-FAKE"]
                            }
                            """, cfg.getModelName(), 240, 180, 420);
                });

        // 3. System ingestion of curated DSA notes with null actor (no HTTP user/audit crash)
        ragIngestionService.ingestSystemDocument(
                "Curated DSA Patterns Guide",
                "MARKDOWN",
                "Sliding window invariants and binary search on answer predicates resolve O(n log n) interview tasks cleanly.",
                DOMAIN_COMMON_ID,
                TOPIC_DSA_ID
        );

        String studentToken = registerStudent("Blueprint Student", "blueprint.student@example.com");

        mockMvc.perform(post("/api/v1/ai/roadmap/topics/{topicId}/study-blueprint", TOPIC_DSA_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("domainId", DOMAIN_COMMON_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicId").value(TOPIC_DSA_ID.toString()))
                .andExpect(jsonPath("$.topicTitle").value("Data Structures & Algorithms"))
                .andExpect(jsonPath("$.stepByStepPlan[0].phaseLabel").value("Phase 1: Core Linear & Hashing Patterns"))
                .andExpect(jsonPath("$.citedSourceIds.length()").value(1))
                .andExpect(jsonPath("$.citedSourceIds[0]").value("SRC-1"))
                .andExpect(jsonPath("$.verifiedCitations[0].documentTitle").value("Curated DSA Patterns Guide"));

        assertThat(aiUsageLogRepository.findAll())
                .anyMatch(log -> "TOPIC_BLUEPRINT".equals(log.getFeatureKey())
                        && "SUCCESS".equals(log.getStatus()));
    }

    @Test
    void curatedRagKnowledgeSeederShouldSkipPlaceholdersAndRunOnlyWithRealApiKey() {
        RagIngestionService mockIngestion = mock(RagIngestionService.class);
        AiProperties props = new AiProperties();

        props.setGeminiApiKey("");
        new CuratedRagKnowledgeSeeder(props, mockIngestion).run(new DefaultApplicationArguments());
        props.setGeminiApiKey("change_me_gemini_api_key");
        new CuratedRagKnowledgeSeeder(props, mockIngestion).run(new DefaultApplicationArguments());
        verify(mockIngestion, never()).ingestSystemDocument(any(), any(), any(), any(), any());

        props.setGeminiApiKey("AIzaSyRealConfiguredKeyForUnitVerification");
        new CuratedRagKnowledgeSeeder(props, mockIngestion).run(new DefaultApplicationArguments());
        verify(mockIngestion, times(8)).ingestSystemDocument(any(), any(), any(), any(), any());
    }
}
