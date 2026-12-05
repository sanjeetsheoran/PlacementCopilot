package com.placementcopilot.phase4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.config.AiProperties;
import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.core.GeminiGenerateResult;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.core.StructuredOutputValidator;
import com.placementcopilot.ai.dto.AnswerEvaluationAiPayload;
import com.placementcopilot.ai.dto.StudyAssistantAiPayload;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.exception.AiProviderException;
import com.placementcopilot.ai.service.AiConfigService;
import com.placementcopilot.ai.service.AiUsageLogService;
import com.placementcopilot.ai.service.PromptTemplateRegistry;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(MockitoExtension.class)
class GeminiGatewayAndValidationUnitTest {

    private ObjectMapper objectMapper;
    private StructuredOutputValidator outputValidator;

    @Mock private AiConfigService aiConfigService;
    @Mock private AiUsageLogService usageLogService;
    @Mock private GeminiGatewayClient mockGateway;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        outputValidator = new StructuredOutputValidator(objectMapper, validator);
    }

    private AiConfig config(String featureKey, String model, String fallback) {
        AiConfig cfg = new AiConfig();
        cfg.setFeatureKey(featureKey);
        cfg.setModelName(model);
        cfg.setFallbackModelName(fallback);
        cfg.setTemperature(new BigDecimal("0.30"));
        cfg.setMaxOutputTokens(2048);
        cfg.setDailyUserLimit(50);
        cfg.setEnabled(true);
        return cfg;
    }

    @Test
    void gatewayRetries429AndFallsBackOn503WithoutLeakingApiKey() {
        AiProperties props = new AiProperties();
        props.setGeminiApiKey("super-secret-gemini-key-12345");
        props.setBaseUrl("https://generativelanguage.googleapis.com");
        props.setMaxRetries(1);
        props.setRetryBaseDelayMs(0L);

        RestClient.Builder builder = RestClient.builder().baseUrl(props.getBaseUrl());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiGatewayClient gateway = new GeminiGatewayClient(builder.build(), props, objectMapper);

        AiConfig cfg = config("MOCK_INTERVIEW", "gemini-2.5-pro", "gemini-2.5-flash");

        // Primary model gets 429 then 503 -> triggers fallback model -> succeeds
        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "super-secret-gemini-key-12345"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        String envelope = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "{\\"question\\": \\"Explain HashMap internals\\", \\"expectedFocusAreas\\": [\\"Buckets\\"], \\"hintsAvailable\\": [\\"Look at hashCode\\"]}"
                      }]
                    }
                  }],
                  "usageMetadata": { "promptTokenCount": 100, "candidatesTokenCount": 40, "totalTokenCount": 140 }
                }
                """;
        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(header("x-goog-api-key", "super-secret-gemini-key-12345"))
                .andRespond(withSuccess(envelope, MediaType.APPLICATION_JSON));

        GeminiGenerateResult result = gateway.generateStructuredJson(
                cfg,
                "system instruction",
                "user prompt",
                GeminiResponseSchemas.mockInterviewQuestionSchema()
        );

        assertThat(result.modelUsed()).isEqualTo("gemini-2.5-flash");
        assertThat(result.promptTokens()).isEqualTo(100);
        assertThat(result.totalTokens()).isEqualTo(140);
        server.verify();

        // Exhausting 429 never exposes API key in exception message
        server.reset();
        server.expect(times(2), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(times(2), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> gateway.generateStructuredJson(cfg, "sys", "usr", null))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> {
                    AiProviderException ape = (AiProviderException) ex;
                    assertThat(ape.getErrorCode()).isEqualTo("AI_RATE_LIMITED");
                    assertThat(ape.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(ape.getMessage()).doesNotContain("super-secret-gemini-key-12345");
                });
        server.verify();
    }

    @Test
    void structuredOutputValidatorEnforcesBeanValidationAndFences() {
        String fencedJson = """
                ```json
                {
                  "overallScore": 84,
                  "rubricScores": { "accuracy": 22, "completeness": 20, "clarity": 21, "depth": 21 },
                  "strengths": ["Clear complexity explanation"],
                  "gaps": ["Mention load factor threshold"],
                  "idealAnswerOutline": "Buckets, hashing, equals/hashCode contract",
                  "followUpQuestion": "What changed in Java 8 HashMap?"
                }
                ```
                """;
        AnswerEvaluationAiPayload parsed = outputValidator.parseAndValidate(fencedJson, AnswerEvaluationAiPayload.class);
        assertThat(parsed.overallScore()).isEqualTo(84);
        assertThat(parsed.rubricScores().accuracy()).isEqualTo(22);

        String invalidBounds = """
                {
                  "overallScore": 145,
                  "rubricScores": { "accuracy": 30, "completeness": 20, "clarity": 20, "depth": 20 },
                  "strengths": [],
                  "gaps": [],
                  "idealAnswerOutline": "Outline",
                  "followUpQuestion": "Follow up"
                }
                """;
        assertThatThrownBy(() -> outputValidator.parseAndValidate(invalidBounds, AnswerEvaluationAiPayload.class))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).getErrorCode()).isEqualTo("AI_INVALID_RESPONSE"));
    }

    @Test
    void executionServiceRepairsMalformedJsonAndLogsValidationErrorIfRepairFails() {
        UUID userId = UUID.randomUUID();
        AiConfig cfg = config("STUDY_ASSISTANT", "gemini-2.5-flash", null);
        PromptTemplateRegistry promptRegistry = new PromptTemplateRegistry();
        AiExecutionService executionService = new AiExecutionService(
                aiConfigService, promptRegistry, mockGateway, outputValidator, usageLogService
        );

        when(aiConfigService.requireEnabledAndConsumeQuota(userId, "STUDY_ASSISTANT")).thenReturn(cfg);

        // Attempt 1 returns invalid JSON; Repair attempt returns valid JSON
        String validStudyJson = """
                {
                  "answer": "For loops execute a fixed or condition-bounded number of iterations.",
                  "keyConcepts": ["Initialization", "Condition", "Increment"],
                  "followUpSuggestions": ["Explain enhanced for-each loop"],
                  "practicePrompt": "Print Fibonacci numbers up to N",
                  "citedSourceIds": []
                }
                """;
        when(mockGateway.generateStructuredJson(eq(cfg), any(), any(), any()))
                .thenReturn(new GeminiGenerateResult("{not-valid-json", "gemini-2.5-flash", 50, 10, 60))
                .thenReturn(new GeminiGenerateResult(validStudyJson, "gemini-2.5-flash", 40, 60, 100));

        AiExecutionService.AiExecutionResult<StudyAssistantAiPayload> res = executionService.executeStructured(
                userId,
                "STUDY_ASSISTANT",
                "Explain loops",
                GeminiResponseSchemas.studyAssistantSchema(),
                StudyAssistantAiPayload.class
        );

        assertThat(res.payload().keyConcepts()).containsExactly("Initialization", "Condition", "Increment");
        verify(usageLogService).recordSuccess(
                eq(userId), eq("STUDY_ASSISTANT"), eq("gemini-2.5-flash"),
                eq(90), eq(70), eq(160), anyInt()
        );

        // Both initial & repair invalid -> logs VALIDATION_ERROR and throws 502 AI_INVALID_RESPONSE
        when(mockGateway.generateStructuredJson(eq(cfg), any(), any(), any()))
                .thenReturn(new GeminiGenerateResult("bad json 1", "gemini-2.5-flash", 20, 10, 30))
                .thenReturn(new GeminiGenerateResult("bad json 2", "gemini-2.5-flash", 20, 10, 30));

        assertThatThrownBy(() -> executionService.executeStructured(
                userId,
                "STUDY_ASSISTANT",
                "Explain loops",
                GeminiResponseSchemas.studyAssistantSchema(),
                StudyAssistantAiPayload.class
        ))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).getErrorCode()).isEqualTo("AI_INVALID_RESPONSE"));

        verify(usageLogService).recordFailure(
                eq(userId), eq("STUDY_ASSISTANT"), eq("gemini-2.5-flash"),
                anyInt(), eq(AiUsageLog.STATUS_VALIDATION_ERROR), eq("AI_INVALID_RESPONSE")
        );
    }
}
