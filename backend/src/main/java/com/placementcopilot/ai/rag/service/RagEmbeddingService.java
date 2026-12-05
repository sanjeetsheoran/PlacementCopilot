package com.placementcopilot.ai.rag.service;

import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.exception.AiProviderException;
import com.placementcopilot.ai.rag.repository.RagVectorJdbcRepository;
import com.placementcopilot.ai.service.AiConfigService;
import com.placementcopilot.ai.service.AiUsageLogService;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class RagEmbeddingService {

    private static final String FEATURE_EMBEDDING = "EMBEDDING";

    private final AiConfigService configService;
    private final GeminiGatewayClient gatewayClient;
    private final AiUsageLogService usageLogService;

    public RagEmbeddingService(
            AiConfigService configService,
            GeminiGatewayClient gatewayClient,
            AiUsageLogService usageLogService
    ) {
        this.configService = configService;
        this.gatewayClient = gatewayClient;
        this.usageLogService = usageLogService;
    }

    public float[] embed(UUID actorUserId, String text) {
        AiConfig config = configService.getConfigOrThrow(FEATURE_EMBEDDING);
        if (!config.isEnabled()) {
            throw AiProviderException.featureDisabled(FEATURE_EMBEDDING);
        }

        long startNanos = System.nanoTime();
        try {
            float[] vector = gatewayClient.generateEmbedding(
                    config,
                    text,
                    RagVectorJdbcRepository.EMBEDDING_DIMENSION
            );
            if (vector == null || vector.length != RagVectorJdbcRepository.EMBEDDING_DIMENSION) {
                throw AiProviderException.invalidResponse(
                        "Invalid embedding dimension received from provider"
                );
            }
            int tokenEst = Math.max(1, (text.length() + 3) / 4);
            if (actorUserId != null) {
                usageLogService.recordSuccess(
                        actorUserId,
                        FEATURE_EMBEDDING,
                        config.getModelName(),
                        tokenEst,
                        0,
                        tokenEst,
                        elapsedMs(startNanos)
                );
            }
            return vector;
        } catch (AiProviderException ex) {
            if (actorUserId != null) {
                usageLogService.recordFailure(
                        actorUserId,
                        FEATURE_EMBEDDING,
                        config.getModelName(),
                        elapsedMs(startNanos),
                        "AI_INVALID_RESPONSE".equals(ex.getErrorCode())
                                ? AiUsageLog.STATUS_VALIDATION_ERROR
                                : AiUsageLog.STATUS_FAILED,
                        ex.getErrorCode()
                );
            }
            throw ex;
        }
    }

    private int elapsedMs(long startNanos) {
        return (int) Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}
