package com.placementcopilot.progress.dto;

import java.util.UUID;

public record SubtopicToggleResponse(
        UUID subtopicId,
        boolean isCompleted,
        UUID topicId,
        String topicStatus,
        String completionSource,
        int completedSubtopicsCount,
        int totalSubtopicsCount,
        ReadinessSummaryDto readinessSnapshot
) {
}
