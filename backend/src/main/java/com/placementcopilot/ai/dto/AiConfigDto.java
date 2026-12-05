package com.placementcopilot.ai.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AiConfigDto(
        UUID id,
        String featureKey,
        String modelName,
        String fallbackModelName,
        BigDecimal temperature,
        Integer maxOutputTokens,
        Integer dailyUserLimit,
        String systemPromptOverride,
        boolean enabled,
        UUID updatedBy,
        Instant updatedAt
) {}
