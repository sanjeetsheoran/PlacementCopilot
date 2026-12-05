package com.placementcopilot.application.dto;

import java.time.Instant;
import java.util.UUID;

public record ApplicationEventDto(
        UUID id,
        String fromStage,
        String toStage,
        String note,
        Instant createdAt
) {
}
