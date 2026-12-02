package com.placementcopilot.progress.dto;

import java.util.List;
import java.util.UUID;

public record TopicToggleResponse(
        UUID topicId,
        String status,
        String completionSource,
        List<UUID> affectedSubtopicIds,
        ReadinessSummaryDto readinessSnapshot
) {
}
