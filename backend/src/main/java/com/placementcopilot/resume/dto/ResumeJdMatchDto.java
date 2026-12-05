package com.placementcopilot.resume.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResumeJdMatchDto(
        UUID id,
        UUID resumeId,
        String targetRole,
        String companyName,
        int matchPercentage,
        int overallScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        List<JdMatcherAiPayload.TailoredBullet> tailoredBullets,
        List<RecommendedSyllabusTopicDto> recommendedTopics,
        List<SkillGapTopicMatchDto> gapTopicMatches,
        List<String> actionPlan,
        String modelUsed,
        Instant createdAt
) {
    public record RecommendedSyllabusTopicDto(
            UUID topicId,
            String slug,
            String title,
            String domainName
    ) {
    }
}
