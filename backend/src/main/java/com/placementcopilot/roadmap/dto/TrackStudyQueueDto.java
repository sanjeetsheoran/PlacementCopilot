package com.placementcopilot.roadmap.dto;

import com.placementcopilot.domain.dto.DomainSummaryDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record TrackStudyQueueDto(
        DomainSummaryDto domain,
        BigDecimal trackReadinessPercent,
        UUID currentFocusTopicId,
        int totalTopics,
        int completedTopics,
        int unlockedTopics,
        int lockedTopics,
        List<RoadmapQueueItemDto> queueItems
) {
}
