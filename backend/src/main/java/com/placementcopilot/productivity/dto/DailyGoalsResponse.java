package com.placementcopilot.productivity.dto;

import java.time.LocalDate;
import java.util.List;

public record DailyGoalsResponse(
        LocalDate date,
        String timezone,
        List<DailyGoalDto> coreGoals,
        List<DailyGoalDto> customGoals
) {
}
