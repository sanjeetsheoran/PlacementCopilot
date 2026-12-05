package com.placementcopilot.ai.service;

import com.placementcopilot.ai.config.AiProperties;
import com.placementcopilot.ai.dto.AiQuotaStatusDto;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.exception.AiProviderException;
import com.placementcopilot.ai.repository.AiConfigRepository;
import com.placementcopilot.common.exception.RateLimitExceededException;
import com.placementcopilot.common.ratelimit.RateLimitService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiConfigService {

    private static final Set<String> INTERACTIVE_FEATURES = Set.of(
            "STUDY_ASSISTANT",
            "MOCK_INTERVIEW",
            "ANSWER_EVALUATION",
            "QUESTION_GENERATOR",
            "AI_MENTOR"
    );

    private final AiConfigRepository configRepository;
    private final AiUsageLogService usageLogService;
    private final RateLimitService rateLimitService;
    private final AiProperties aiProperties;

    public AiConfigService(
            AiConfigRepository configRepository,
            AiUsageLogService usageLogService,
            RateLimitService rateLimitService,
            AiProperties aiProperties
    ) {
        this.configRepository = configRepository;
        this.usageLogService = usageLogService;
        this.rateLimitService = rateLimitService;
        this.aiProperties = aiProperties;
    }

    @Transactional(readOnly = true)
    public AiConfig getConfigOrThrow(String featureKey) {
        return configRepository.findByFeatureKey(featureKey)
                .orElseThrow(() -> AiProviderException.serviceUnavailable(
                        "AI configuration missing for feature: " + featureKey
                ));
    }

    public AiConfig requireEnabledAndConsumeQuota(UUID userId, String featureKey) {
        AiConfig config = getConfigOrThrow(featureKey);
        if (!config.isEnabled()) {
            throw AiProviderException.featureDisabled(featureKey);
        }

        try {
            rateLimitService.checkAndConsume(
                    "rl:ai:burst:" + userId,
                    Math.max(1, aiProperties.getBurstLimitPerMinute()),
                    60L
            );
        } catch (RateLimitExceededException ex) {
            usageLogService.recordFailure(
                    userId,
                    featureKey,
                    config.getModelName(),
                    0,
                    AiUsageLog.STATUS_RATE_LIMITED,
                    "AI_BURST_LIMIT_EXCEEDED"
            );
            throw ex;
        }

        long usedToday = usageLogService.countTodaySuccessUsage(userId, featureKey);
        if (usedToday >= config.getDailyUserLimit()) {
            usageLogService.recordFailure(
                    userId,
                    featureKey,
                    config.getModelName(),
                    0,
                    AiUsageLog.STATUS_RATE_LIMITED,
                    "AI_DAILY_QUOTA_EXCEEDED"
            );
            throw new RateLimitExceededException(
                    "Daily AI quota exceeded for " + featureKey + " (" + config.getDailyUserLimit() + "/day).",
                    3600L
            );
        }

        return config;
    }

    @Transactional(readOnly = true)
    public List<AiQuotaStatusDto> getQuotaStatuses(UUID userId) {
        return configRepository.findAllByOrderByFeatureKeyAsc().stream()
                .filter(c -> INTERACTIVE_FEATURES.contains(c.getFeatureKey()))
                .map(c -> {
                    long used = usageLogService.countTodaySuccessUsage(userId, c.getFeatureKey());
                    long remaining = Math.max(0L, c.getDailyUserLimit() - used);
                    return new AiQuotaStatusDto(
                            c.getFeatureKey(),
                            c.getModelName(),
                            c.isEnabled(),
                            c.getDailyUserLimit(),
                            used,
                            remaining
                    );
                })
                .toList();
    }
}
