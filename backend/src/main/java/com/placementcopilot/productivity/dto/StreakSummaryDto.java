package com.placementcopilot.productivity.dto;

import java.time.LocalDate;

public record StreakSummaryDto(
        int currentStreak,
        int longestStreak,
        boolean studiedToday,
        int todayMinutes,
        int todayGoalsCompleted,
        LocalDate todayDate,
        String timezone
) {
}
