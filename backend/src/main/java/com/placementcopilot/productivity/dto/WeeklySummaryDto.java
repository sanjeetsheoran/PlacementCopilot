package com.placementcopilot.productivity.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record WeeklySummaryDto(
        LocalDate startDate,
        LocalDate endDate,
        String timezone,
        int totalMinutes,
        int totalGoalsCompleted,
        BigDecimal dailyAverageMinutes,
        int activeDaysCount,
        List<HeatmapDayDto> days
) {
}
