package com.placementcopilot.analytics.dto;

import java.time.LocalDate;
import java.util.List;

public record StudentActivityTrendDto(
        LocalDate startDate,
        LocalDate endDate,
        String timezone,
        int days,
        List<TrendPoint> points
) {
    public record TrendPoint(
            LocalDate date,
            int studyMinutes,
            int goalsCompleted,
            int applicationsCreated
    ) {
    }
}
