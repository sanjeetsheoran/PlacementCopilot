package com.placementcopilot.productivity.dto;

import java.time.LocalDate;

public record HeatmapDayDto(
        LocalDate date,
        int minutesStudied,
        int goalsCompleted,
        int streakCount,
        int intensityLevel
) {
}
