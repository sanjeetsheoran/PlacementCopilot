package com.placementcopilot.resume.dto;

import java.util.List;

public record ResumeDetailDto(
        ResumeSummaryDto summary,
        String extractedTextPreview,
        List<ResumeAnalysisDto> atsAnalyses,
        List<ResumeJdMatchDto> jdMatches
) {
}
