package com.placementcopilot.progress.dto;

import java.time.Instant;
import java.util.UUID;

public record TopicNotesResponse(
        UUID topicId,
        String notes,
        Instant updatedAt
) {
}
