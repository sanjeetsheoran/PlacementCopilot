package com.placementcopilot.ai.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.config.AiProperties;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.exception.AiProviderException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Service
public class GeminiGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiGatewayClient.class);
    private static final Set<String> FOCUSED_ANALYTICAL_FEATURES = Set.of(
            "TOPIC_BLUEPRINT",
            "STUDY_ASSISTANT",
            "ANSWER_EVALUATION",
            "MOCK_INTERVIEW",
            "QUESTION_GENERATOR",
            "AI_MENTOR",
            "RESUME_ANALYZER",
            "JD_MATCHER"
    );

    private final RestClient restClient;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    @Autowired
    public GeminiGatewayClient(AiProperties aiProperties, ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(Math.max(500, aiProperties.getConnectTimeoutMs())));
        factory.setReadTimeout(Duration.ofMillis(Math.max(1000, aiProperties.getReadTimeoutMs())));

        this.restClient = RestClient.builder()
                .baseUrl(aiProperties.getBaseUrl())
                .requestFactory(factory)
                .build();
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
    }

    public GeminiGatewayClient(RestClient restClient, AiProperties aiProperties, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
    }

    public GeminiGenerateResult generateStructuredJson(
            AiConfig config,
            String systemInstruction,
            String userPrompt,
            Map<String, Object> responseSchema
    ) {
        if (!StringUtils.hasText(aiProperties.getGeminiApiKey())) {
            throw AiProviderException.serviceUnavailable(
                    "Gemini AI provider is not configured on the server."
            );
        }

        String primaryModel = config.getModelName();
        String fallbackModel = config.getFallbackModelName();

        AiProviderException primaryFailure;
        try {
            return invokeWithRetries(primaryModel, config, systemInstruction, userPrompt, responseSchema);
        } catch (AiProviderException ex) {
            primaryFailure = ex;
        }

        if (StringUtils.hasText(fallbackModel)
                && !fallbackModel.equals(primaryModel)
                && ("AI_RATE_LIMITED".equals(primaryFailure.getErrorCode())
                        || "AI_SERVICE_UNAVAILABLE".equals(primaryFailure.getErrorCode()))) {
            log.warn("Primary model {} failed ({}), trying fallback model {}",
                    primaryModel, primaryFailure.getErrorCode(), fallbackModel);
            return invokeWithRetries(fallbackModel, config, systemInstruction, userPrompt, responseSchema);
        }

        throw primaryFailure;
    }

    private GeminiGenerateResult invokeWithRetries(
            String modelName,
            AiConfig config,
            String systemInstruction,
            String userPrompt,
            Map<String, Object> responseSchema
    ) {
        int maxAttempts = Math.max(1, 1 + aiProperties.getMaxRetries());
        AiProviderException lastRetryable = null;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            try {
                return executeSingleHttpCall(modelName, config, systemInstruction, userPrompt, responseSchema);
            } catch (HttpClientErrorException ex) {
                int status = ex.getStatusCode().value();
                if (status == 429) {
                    lastRetryable = AiProviderException.upstreamRateLimited(
                            "Gemini AI is currently rate-limited upstream. Please try again shortly."
                    );
                    sleepBackoff(attempt);
                    continue;
                }
                if (status == 401 || status == 403) {
                    log.error("Gemini authentication error (status={}) for model={}", status, modelName);
                    throw AiProviderException.serviceUnavailable(
                            "AI service credentials are invalid or unauthorized."
                    );
                }
                log.warn("Gemini client error (status={}) for model={}", status, modelName);
                throw AiProviderException.serviceUnavailable("AI request rejected by upstream provider.");
            } catch (HttpServerErrorException ex) {
                log.warn("Gemini server error (status={}) on attempt {}/{}", ex.getStatusCode().value(), attempt + 1, maxAttempts);
                lastRetryable = AiProviderException.serviceUnavailable(
                        "Gemini AI service is temporarily unavailable."
                );
                sleepBackoff(attempt);
            } catch (ResourceAccessException ex) {
                log.warn("Gemini timeout/network error on attempt {}/{}: {}", attempt + 1, maxAttempts, ex.getMessage());
                lastRetryable = AiProviderException.serviceUnavailable(
                        "Gemini AI request timed out or could not reach the upstream service."
                );
                sleepBackoff(attempt);
            }
        }

        throw lastRetryable != null
                ? lastRetryable
                : AiProviderException.serviceUnavailable("Gemini AI request failed after retries.");
    }

    private GeminiGenerateResult executeSingleHttpCall(
            String modelName,
            AiConfig config,
            String systemInstruction,
            String userPrompt,
            Map<String, Object> responseSchema
    ) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", resolveFocusedTemperature(config));
        generationConfig.put("maxOutputTokens", config.getMaxOutputTokens());
        generationConfig.put("responseMimeType", "application/json");
        if (responseSchema != null && !responseSchema.isEmpty()) {
            generationConfig.put("responseSchema", responseSchema);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of(
                "parts", List.of(Map.of("text", systemInstruction))
        ));
        body.put("contents", List.of(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userPrompt))
        )));
        body.put("generationConfig", generationConfig);

        String responseBody = restClient.post()
                .uri("/v1beta/models/{model}:generateContent", modelName)
                .contentType(MediaType.APPLICATION_JSON)
                .header("x-goog-api-key", aiProperties.getGeminiApiKey())
                .body(body)
                .retrieve()
                .body(String.class);

        return parseGeminiEnvelope(responseBody, modelName);
    }

    private double resolveFocusedTemperature(AiConfig config) {
        if (config == null || config.getTemperature() == null) {
            return 0.30;
        }
        double configured = config.getTemperature().doubleValue();
        if (FOCUSED_ANALYTICAL_FEATURES.contains(config.getFeatureKey())) {
            return Math.max(0.25, Math.min(0.35, configured));
        }
        return configured;
    }

    public float[] generateEmbedding(AiConfig config, String text, int expectedDimension) {
        if (!StringUtils.hasText(aiProperties.getGeminiApiKey())) {
            throw AiProviderException.serviceUnavailable(
                    "Gemini AI provider is not configured on the server."
            );
        }
        String modelName = config.getModelName();
        int maxAttempts = Math.max(1, 1 + aiProperties.getMaxRetries());
        AiProviderException lastRetryable = null;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            try {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("content", Map.of("parts", List.of(Map.of("text", text))));
                body.put("outputDimensionality", expectedDimension);

                String responseBody = restClient.post()
                        .uri("/v1beta/models/{model}:embedContent", modelName)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-goog-api-key", aiProperties.getGeminiApiKey())
                        .body(body)
                        .retrieve()
                        .body(String.class);

                return parseEmbeddingEnvelope(responseBody, expectedDimension);
            } catch (HttpClientErrorException ex) {
                int status = ex.getStatusCode().value();
                if (status == 429) {
                    lastRetryable = AiProviderException.upstreamRateLimited(
                            "Gemini Embedding API is rate-limited upstream. Please retry shortly."
                    );
                    sleepBackoff(attempt);
                    continue;
                }
                if (status == 401 || status == 403) {
                    throw AiProviderException.serviceUnavailable("AI service credentials are invalid or unauthorized.");
                }
                throw AiProviderException.serviceUnavailable("Embedding request rejected by upstream provider.");
            } catch (HttpServerErrorException | ResourceAccessException ex) {
                lastRetryable = AiProviderException.serviceUnavailable("Gemini Embedding API is temporarily unavailable.");
                sleepBackoff(attempt);
            }
        }
        throw lastRetryable != null
                ? lastRetryable
                : AiProviderException.serviceUnavailable("Gemini Embedding request failed after retries.");
    }

    private float[] parseEmbeddingEnvelope(String responseBody, int expectedDimension) {
        if (!StringUtils.hasText(responseBody)) {
            throw AiProviderException.invalidResponse("Empty response returned from Gemini Embedding API.");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode values = root.path("embedding").path("values");
            if (!values.isArray() || values.size() != expectedDimension) {
                throw AiProviderException.invalidResponse(
                        "Expected " + expectedDimension + "-d embedding vector but received "
                                + (values.isArray() ? values.size() : 0)
                );
            }
            float[] vector = new float[expectedDimension];
            for (int i = 0; i < expectedDimension; i++) {
                vector[i] = (float) values.get(i).asDouble();
            }
            return vector;
        } catch (AiProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AiProviderException.invalidResponse("Failed to parse Gemini embedding response.");
        }
    }

    private GeminiGenerateResult parseGeminiEnvelope(String responseBody, String modelName) {
        if (!StringUtils.hasText(responseBody)) {
            throw AiProviderException.invalidResponse("Empty response returned from Gemini API.");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw AiProviderException.invalidResponse("Gemini returned no completion candidates.");
            }
            JsonNode parts = candidates.get(0).path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                throw AiProviderException.invalidResponse("Gemini returned empty content parts.");
            }

            StringBuilder textBuilder = new StringBuilder();
            for (JsonNode part : parts) {
                if (part.hasNonNull("text")) {
                    textBuilder.append(part.get("text").asText());
                }
            }
            String rawText = textBuilder.toString().trim();
            if (!StringUtils.hasText(rawText)) {
                throw AiProviderException.invalidResponse("Gemini returned blank response text.");
            }

            JsonNode usage = root.path("usageMetadata");
            int promptTokens = usage.path("promptTokenCount").asInt(0);
            int completionTokens = usage.path("candidatesTokenCount").asInt(0);
            int totalTokens = usage.path("totalTokenCount").asInt(promptTokens + completionTokens);

            return new GeminiGenerateResult(rawText, modelName, promptTokens, completionTokens, totalTokens);
        } catch (AiProviderException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AiProviderException.invalidResponse("Failed to parse Gemini response envelope.");
        }
    }

    private void sleepBackoff(int attempt) {
        long base = Math.max(0L, aiProperties.getRetryBaseDelayMs());
        if (base == 0L) {
            return;
        }
        try {
            Thread.sleep(base * (attempt + 1L));
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
