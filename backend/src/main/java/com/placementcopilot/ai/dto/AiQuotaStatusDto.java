package com.placementcopilot.ai.dto;

public record AiQuotaStatusDto(
        String featureKey,
        String modelName,
        boolean enabled,
        int dailyLimit,
        long usedToday,
        long remainingToday
) {
}
