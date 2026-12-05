package com.placementcopilot.resume.dto;

import java.time.Instant;
import java.util.UUID;

public record ResumeAnalysisHistoryItemDto(
        UUID id,
        UUID resumeId,
        String resumeFilename,
        String analysisType,
        String targetRole,
        String companyName,
        int overallScore,
        Integer matchPercentage,
        String modelUsed,
        Instant createdAt,
        ResumeAnalysisDto atsAnalysis,
        ResumeJdMatchDto jdMatch
) {
}
