package com.placementcopilot.admin.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PlatformAnalyticsDto(
        long totalStudents,
        long activeStudents,
        long verifiedStudents,
        long studentsWithActiveStreak,
        long totalDomains,
        long totalTopics,
        long totalSubtopics,
        long publishedSyllabusVersions,
        long totalResumes,
        Double averageAtsScore,
        long totalApplications,
        Map<String, Long> applicationFunnel,
        long totalAiRequests,
        long failedOrLimitedAiRequests,
        double aiErrorRatePercent,
        long totalAiTokens,
        List<DomainEnrollmentStatDto> domainEnrollments,
        List<AiFeatureUsageStatDto> aiFeatureUsage
) {
    public record DomainEnrollmentStatDto(
            UUID domainId,
            String domainName,
            boolean mandatory,
            long enrolledCount
    ) {}

    public record AiFeatureUsageStatDto(
            String featureKey,
            long totalCalls,
            long successCalls,
            long errorOrLimitedCalls,
            long totalTokens
    ) {}
}
