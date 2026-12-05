package com.placementcopilot.ai.core;

import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.exception.AiProviderException;
import com.placementcopilot.ai.service.AiConfigService;
import com.placementcopilot.ai.service.AiUsageLogService;
import com.placementcopilot.ai.service.PromptTemplateRegistry;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AiExecutionService {

    private static final Logger log = LoggerFactory.getLogger(AiExecutionService.class);

    private final AiConfigService configService;
    private final PromptTemplateRegistry promptRegistry;
    private final GeminiGatewayClient gatewayClient;
    private final StructuredOutputValidator outputValidator;
    private final AiUsageLogService usageLogService;

    public AiExecutionService(
            AiConfigService configService,
            PromptTemplateRegistry promptRegistry,
            GeminiGatewayClient gatewayClient,
            StructuredOutputValidator outputValidator,
            AiUsageLogService usageLogService
    ) {
        this.configService = configService;
        this.promptRegistry = promptRegistry;
        this.gatewayClient = gatewayClient;
        this.outputValidator = outputValidator;
        this.usageLogService = usageLogService;
    }

    public record AiExecutionResult<T>(T payload, String modelUsed) {
    }

    public <T> AiExecutionResult<T> executeStructured(
            UUID userId,
            String featureKey,
            String userPrompt,
            Map<String, Object> responseSchema,
            Class<T> targetClass
    ) {
        AiConfig config = configService.requireEnabledAndConsumeQuota(userId, featureKey);
        String systemPrompt = promptRegistry.resolveSystemPrompt(config);
        long startNanos = System.nanoTime();

        GeminiGenerateResult initial;
        try {
            initial = gatewayClient.generateStructuredJson(config, systemPrompt, userPrompt, responseSchema);
        } catch (AiProviderException ex) {
            usageLogService.recordFailure(
                    userId,
                    featureKey,
                    config.getModelName(),
                    elapsedMs(startNanos),
                    AiUsageLog.STATUS_FAILED,
                    ex.getErrorCode()
            );
            throw ex;
        }

        int promptTokens = initial.promptTokens();
        int completionTokens = initial.completionTokens();
        int totalTokens = initial.totalTokens();
        String modelUsed = initial.modelUsed();

        try {
            T validated = outputValidator.parseAndValidate(initial.rawText(), targetClass);
            usageLogService.recordSuccess(
                    userId,
                    featureKey,
                    modelUsed,
                    promptTokens,
                    completionTokens,
                    totalTokens,
                    elapsedMs(startNanos)
            );
            return new AiExecutionResult<>(validated, modelUsed);
        } catch (AiProviderException validationEx) {
            log.warn("Initial structured validation failed for feature={}, attempting 1 repair pass: {}",
                    featureKey, validationEx.getMessage());
        }

        // Single corrective repair pass
        String repairPrompt = "Your previous JSON output failed strict schema validation.\n"
                + "<previous_output>\n" + initial.rawText() + "\n</previous_output>\n"
                + "Return strictly valid JSON satisfying every required field and constraint for the original task.";

        try {
            GeminiGenerateResult repaired = gatewayClient.generateStructuredJson(
                    config,
                    systemPrompt,
                    repairPrompt,
                    responseSchema
            );
            promptTokens += repaired.promptTokens();
            completionTokens += repaired.completionTokens();
            totalTokens += repaired.totalTokens();
            modelUsed = repaired.modelUsed();

            T validated = outputValidator.parseAndValidate(repaired.rawText(), targetClass);
            usageLogService.recordSuccess(
                    userId,
                    featureKey,
                    modelUsed,
                    promptTokens,
                    completionTokens,
                    totalTokens,
                    elapsedMs(startNanos)
            );
            return new AiExecutionResult<>(validated, modelUsed);
        } catch (AiProviderException ex) {
            String status = "AI_INVALID_RESPONSE".equals(ex.getErrorCode())
                    ? AiUsageLog.STATUS_VALIDATION_ERROR
                    : AiUsageLog.STATUS_FAILED;
            usageLogService.recordFailure(
                    userId,
                    featureKey,
                    modelUsed,
                    elapsedMs(startNanos),
                    status,
                    ex.getErrorCode()
            );
            throw ex;
        }
    }

    private int elapsedMs(long startNanos) {
        return (int) Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}
