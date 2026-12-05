package com.placementcopilot.resume.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResumeAnalysisDto(
        UUID id,
        UUID resumeId,
        String targetRole,
        int atsScore,
        int overallScore,
        List<String> strengths,
        List<String> weaknesses,
        List<String> missingSections,
        List<ResumeAnalyzerAiPayload.BulletImprovement> bulletImprovements,
        List<String> recommendedKeywords,
        List<ResumeAnalyzerAiPayload.SectionFeedback> sectionFeedback,
        List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> recommendedTopics,
        List<SkillGapTopicMatchDto> gapTopicMatches,
        String modelUsed,
        Instant createdAt
) {
}
