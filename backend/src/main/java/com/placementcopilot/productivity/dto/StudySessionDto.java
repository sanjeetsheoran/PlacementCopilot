package com.placementcopilot.productivity.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StudySessionDto(
        UUID id,
        LocalDate sessionDate,
        String mode,
        String status,
        Instant startedAt,
        Instant endedAt,
        int durationMinutes,
        UUID domainId,
        String domainName,
        UUID topicId,
        String topicTitle,
        UUID subtopicId,
        String subtopicTitle,
        String notes
) {
}
