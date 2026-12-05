package com.placementcopilot.ai.service;

import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.repository.AiUsageLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiUsageLogService {

    private final AiUsageLogRepository usageLogRepository;
    private final Clock clock;

    public AiUsageLogService(AiUsageLogRepository usageLogRepository, Clock systemClock) {
        this.usageLogRepository = usageLogRepository;
        this.clock = systemClock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(
            UUID userId,
            String featureKey,
            String modelName,
            int promptTokens,
            int completionTokens,
            int totalTokens,
            int latencyMs
    ) {
        saveLog(
                userId,
                featureKey,
                modelName,
                promptTokens,
                completionTokens,
                totalTokens,
                latencyMs,
                AiUsageLog.STATUS_SUCCESS,
                null
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(
            UUID userId,
            String featureKey,
            String modelName,
            int latencyMs,
            String status,
            String errorCode
    ) {
        saveLog(userId, featureKey, modelName, 0, 0, 0, latencyMs, status, errorCode);
    }

    @Transactional(readOnly = true)
    public long countTodaySuccessUsage(UUID userId, String featureKey) {
        LocalDate todayUtc = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        Instant start = todayUtc.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = todayUtc.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return usageLogRepository.countByUserIdAndFeatureKeyAndStatusAndCreatedAtBetween(
                userId,
                featureKey,
                AiUsageLog.STATUS_SUCCESS,
                start,
                end
        );
    }

    private void saveLog(
            UUID userId,
            String featureKey,
            String modelName,
            int promptTokens,
            int completionTokens,
            int totalTokens,
            int latencyMs,
            String status,
            String errorCode
    ) {
        AiUsageLog log = new AiUsageLog();
        log.setUserId(userId);
        log.setFeatureKey(featureKey);
        log.setModelName(modelName != null ? modelName : "unknown");
        log.setPromptTokens(Math.max(0, promptTokens));
        log.setCompletionTokens(Math.max(0, completionTokens));
        log.setTotalTokens(Math.max(0, totalTokens));
        log.setLatencyMs(Math.max(0, latencyMs));
        log.setStatus(status);
        log.setErrorCode(errorCode);
        usageLogRepository.save(log);
    }
}
