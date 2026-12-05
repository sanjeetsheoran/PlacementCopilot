package com.placementcopilot.productivity.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DailyGoalDto(
        UUID id,
        LocalDate goalDate,
        String slotType,
        Integer slotNumber,
        String title,
        UUID domainId,
        String domainName,
        UUID topicId,
        String topicTitle,
        Integer targetMinutes,
        boolean completed,
        Instant completedAt,
        Instant createdAt
) {
}
