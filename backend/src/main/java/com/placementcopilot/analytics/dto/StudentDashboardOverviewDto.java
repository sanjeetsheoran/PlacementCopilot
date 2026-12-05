package com.placementcopilot.analytics.dto;

import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record StudentDashboardOverviewDto(
        ReadinessSummaryDto readiness,
        int currentStreak,
        int longestStreak,
        boolean studiedToday,
        int todayMinutes,
        int todayCoreGoalsCompleted,
        int todayCoreGoalsTotal,
        int weeklyStudyMinutes,
        BigDecimal weeklyDailyAverageMinutes,
        int weeklyActiveDays,
        int totalResumes,
        Integer latestAtsScore,
        Integer latestMatchPercentage,
        long totalAiEvaluations,
        BigDecimal averageEvaluationScore,
        long unreadNotifications,
        Map<String, Long> applicationFunnel,
        int totalApplications,
        List<RecommendedTopicDto> nextRecommendedTopics
) {
}
