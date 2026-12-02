package com.placementcopilot.progress.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReadinessSummaryDto(
        BigDecimal overallReadinessPercent,
        BigDecimal totalUniqueWeight,
        BigDecimal completedUniqueWeight,
        int uniqueTopicsCount,
        int completedUniqueTopicsCount,
        String disclaimer,
        List<TrackReadinessDto> tracks
) {
    public static final String PROGRESS_DISCLAIMER =
            "Represents learning progress, not actual placement probability";
}
